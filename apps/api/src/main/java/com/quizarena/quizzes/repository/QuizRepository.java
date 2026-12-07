package com.quizarena.quizzes.repository;
import com.quizarena.quizzes.model.Quiz;
import java.util.*;
import org.springframework.stereotype.Repository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import static com.quizarena.attempts.repository.AttemptRepository.s;
@Repository
public class QuizRepository {
    private final Quiz quiz = new Quiz("aws-basics", "AWS Serverless Fundamentals", List.of(
        new Quiz.Question("q1", "¿Qué servicio ejecuta código bajo demanda?", List.of("S3", "Lambda", "Route 53")),
        new Quiz.Question("q2", "¿Qué servicio entrega contenido desde una CDN?", List.of("CloudFront", "DynamoDB", "IAM")),
        new Quiz.Question("q3", "¿Qué base de datos NoSQL administrada usaremos?", List.of("RDS", "EKS", "DynamoDB"))
    ));
    private final Map<String, Integer> solutions = Map.of("q1", 1, "q2", 0, "q3", 2);
    private final DynamoDbClient db;
    private final String table;
    // In-memory fixture only for unit tests; Spring always selects the injected constructor.
    public QuizRepository(){this.db=null;this.table=null;}
    @Autowired public QuizRepository(DynamoDbClient db,@Value("${QUIZ_CATALOG_TABLE}") String table){this.db=db;this.table=table;}
    public record CatalogEntry(Quiz quiz,String version,Map<String,Integer> solutions){}
    private List<CatalogEntry> catalog() {
        if(db==null)return List.of(new CatalogEntry(quiz,"v1",solutions));
        var items=db.query(r->r.tableName(table).consistentRead(true).keyConditionExpression("pk = :pk")
            .expressionAttributeValues(Map.of(":pk",s("CATALOG")))).items();
        return items.stream().map(this::decode).toList();
    }
    private CatalogEntry decode(Map<String,AttributeValue> m){
        var answers=new HashMap<String,Integer>();
        var questions=m.get("questions").l().stream().map(a->{
            var x=a.m();String id=x.get("id").s();answers.put(id,Integer.parseInt(x.get("correct").n()));
            return new Quiz.Question(id,x.get("text").s(),x.get("options").l().stream().map(AttributeValue::s).toList());
        }).toList();
        return new CatalogEntry(new Quiz(m.get("sk").s(),m.get("title").s(),questions),m.get("version").s(),Map.copyOf(answers));
    }
    public List<Quiz> findAll(){return catalog().stream().map(CatalogEntry::quiz).toList();}
    public Optional<CatalogEntry> entry(String id){
        if(db==null)return quiz.id().equals(id)?Optional.of(new CatalogEntry(quiz,"v1",solutions)):Optional.empty();
        var item=db.getItem(r->r.tableName(table).key(Map.of("pk",s("CATALOG"),"sk",s(id))).consistentRead(true)).item();
        return item.isEmpty()?Optional.empty():Optional.of(decode(item));
    }
    public Optional<Quiz> findById(String id){return entry(id).map(CatalogEntry::quiz);}
    public int answerFor(String questionId){return solutions.get(questionId);}
}
