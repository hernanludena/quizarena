package com.quizarena.leaderboard.repository;

import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import static com.quizarena.attempts.repository.AttemptRepository.*;

@Repository
public class LeaderboardRepository {
    private final DynamoDbClient db;
    private final String table;
    public LeaderboardRepository(DynamoDbClient db, @Value("${QUIZ_LEADERBOARD_TABLE}") String table) { this.db=db; this.table=table; }
    public record Entry(String player, int correct, int total, long durationMs) {}
    public record Page(List<Entry> entries, String nextCursor) {}
    public static String rank(int correct, long duration, String guest) {
        return String.format(Locale.ROOT, "%06d#%012d#%s", 999999-correct, duration, guest);
    }
    private Map<String,AttributeValue> key(String set, String guest) { return Map.of("setId",s(set),"guestId",s(guest)); }
    public Optional<TransactWriteItem> bestWrite(String set, String guest, int correct, int total, long duration) {
        var current=db.getItem(r -> r.tableName(table).key(key(set,guest)).consistentRead(true)).item();
        String candidate=rank(correct,duration,guest);
        if (!current.isEmpty() && current.get("rankKey").s().compareTo(candidate)<=0) return Optional.empty();
        var item=new HashMap<>(key(set,guest));
        item.put("rankKey",s(candidate)); item.put("correct",n(correct)); item.put("total",n(total)); item.put("durationMs",n(duration));
        var put=Put.builder().tableName(table).item(item);
        if (current.isEmpty()) put.conditionExpression("attribute_not_exists(setId)");
        else put.conditionExpression("rankKey = :old").expressionAttributeValues(Map.of(":old",current.get("rankKey")));
        return Optional.of(TransactWriteItem.builder().put(put.build()).build());
    }
    public Page top(String set, String cursor) {
        var q=QueryRequest.builder().tableName(table).indexName("ranking").keyConditionExpression("setId = :set")
            .expressionAttributeValues(Map.of(":set",s(set))).limit(20).scanIndexForward(true);
        if(cursor!=null && !cursor.isBlank()) {
            if(!cursor.matches("[0-9]{6}#[0-9]{12}#[0-9a-f]{64}")) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid cursor");
            String guest=cursor.substring(cursor.lastIndexOf('#')+1);
            q.exclusiveStartKey(Map.of("setId",s(set),"guestId",s(guest),"rankKey",s(cursor)));
        }
        var page=db.query(q.build());
        var entries=page.items().stream().map(m -> new Entry("Player-"+m.get("guestId").s().substring(0,10),
            Integer.parseInt(m.get("correct").n()),Integer.parseInt(m.get("total").n()),Long.parseLong(m.get("durationMs").n()))).toList();
        return new Page(entries,page.lastEvaluatedKey().isEmpty()?null:page.lastEvaluatedKey().get("rankKey").s());
    }
}
