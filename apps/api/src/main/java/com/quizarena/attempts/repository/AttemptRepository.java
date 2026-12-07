package com.quizarena.attempts.repository;

import com.quizarena.attempts.model.Attempt;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

@Repository
public class AttemptRepository {
    private final DynamoDbClient db;
    private final String table;
    public AttemptRepository(DynamoDbClient db, @Value("${QUIZ_ATTEMPTS_TABLE}") String table) {
        this.db = db; this.table = table;
    }
    public static AttributeValue s(String v) { return AttributeValue.fromS(v); }
    public static AttributeValue n(long v) { return AttributeValue.fromN(Long.toString(v)); }
    private static long number(Map<String,AttributeValue> m, String k) { return Long.parseLong(m.get(k).n()); }
    private Map<String,AttributeValue> key(String guest, String sk) { return Map.of("pk", s(guest), "sk", s(sk)); }
    public Optional<Attempt> find(String guest, String id) {
        var item = db.getItem(r -> r.tableName(table).key(key(guest, "ATTEMPT#" + id)).consistentRead(true)).item();
        if (item.isEmpty()) return Optional.empty();
        return Optional.of(decode(id,item));
    }
    private Attempt decode(String id,Map<String,AttributeValue> item) {
        boolean done = item.containsKey("correct");
        return new Attempt(id, item.get("setId").s(), item.get("version").s(),
            number(item,"startedAt"), number(item,"expiresAt"), item.get("status").s(),
            done ? (int) number(item,"correct") : null, done ? (int) number(item,"total") : null,
            done ? number(item,"durationMs") : null);
    }
    public record Page(List<Attempt> items,String nextCursor) {}
    public Page history(String guest,String cursor) {
        var q=QueryRequest.builder().tableName(table).consistentRead(true).limit(20)
            .keyConditionExpression("pk = :pk AND begins_with(sk, :prefix)")
            .expressionAttributeValues(Map.of(":pk",s(guest),":prefix",s("ATTEMPT#")));
        if(cursor!=null) q.exclusiveStartKey(key(guest,"ATTEMPT#"+cursor));
        var page=db.query(q.build());
        return new Page(page.items().stream().map(m->decode(m.get("sk").s().substring(8),m)).toList(),
            page.lastEvaluatedKey().isEmpty()?null:page.lastEvaluatedKey().get("sk").s().substring(8));
    }
    public void start(String guest, Attempt a) {
        var item = new HashMap<>(key(guest, "ATTEMPT#" + a.id()));
        item.put("setId", s(a.setId())); item.put("version", s(a.version()));
        item.put("status", s("STARTED")); item.put("startedAt", n(a.startedAt())); item.put("expiresAt", n(a.expiresAt()));
        item.put("ttl", n(a.expiresAt()/1000 + 7*86400));
        var lock = new HashMap<>(key(guest, "LOCK#" + a.setId()));
        lock.put("attemptId", s(a.id())); lock.put("expiresAt", n(a.expiresAt())); lock.put("ttl", n(a.expiresAt()/1000 + 86400));
        db.transactWriteItems(r -> r.transactItems(
            TransactWriteItem.builder().put(Put.builder().tableName(table).item(item).conditionExpression("attribute_not_exists(pk)").build()).build(),
            TransactWriteItem.builder().put(Put.builder().tableName(table).item(lock)
                .conditionExpression("attribute_not_exists(pk) OR expiresAt <= :now").expressionAttributeValues(Map.of(":now", n(a.startedAt()))).build()).build()));
    }
    public List<TransactWriteItem> finishWrites(String guest, Attempt a, long now, int correct, int total) {
        var update = Update.builder().tableName(table).key(key(guest, "ATTEMPT#" + a.id()))
            .updateExpression("SET #st = :done, #correct = :correct, #total = :total, #duration = :duration")
            .conditionExpression("#st = :started AND expiresAt > :now")
            .expressionAttributeNames(Map.of("#st","status","#correct","correct","#total","total","#duration","durationMs"))
            .expressionAttributeValues(Map.of(":done",s("COMPLETED"),":started",s("STARTED"),":now",n(now),
                ":correct",n(correct),":total",n(total),":duration",n(Math.max(0, now-a.startedAt())))).build();
        var delete = Delete.builder().tableName(table).key(key(guest,"LOCK#" + a.setId()))
            .conditionExpression("attemptId = :id").expressionAttributeValues(Map.of(":id",s(a.id()))).build();
        return List.of(TransactWriteItem.builder().update(update).build(), TransactWriteItem.builder().delete(delete).build());
    }
    public void commit(List<TransactWriteItem> writes) {
        db.transactWriteItems(r -> r.transactItems(writes));
    }
}
