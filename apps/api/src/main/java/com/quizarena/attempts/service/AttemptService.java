package com.quizarena.attempts.service;

import com.quizarena.attempts.model.Attempt;
import com.quizarena.attempts.repository.AttemptRepository;
import com.quizarena.leaderboard.repository.LeaderboardRepository;
import com.quizarena.quizzes.service.QuizService;
import java.time.Clock;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;

@Service
public class AttemptService {
    private static final long LIMIT_MS=120_000;
    private final AttemptRepository attempts;
    private final LeaderboardRepository ranking;
    private final QuizService quizzes;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired
    public AttemptService(AttemptRepository attempts, LeaderboardRepository ranking, QuizService quizzes) {
        this(attempts,ranking,quizzes,Clock.systemUTC());
    }
    AttemptService(AttemptRepository attempts, LeaderboardRepository ranking, QuizService quizzes, Clock clock) {
        this.attempts=attempts; this.ranking=ranking; this.quizzes=quizzes; this.clock=clock;
    }
    public record View(Attempt attempt,long serverNow) {}
    private View view(Attempt a) {
        long now=clock.millis();
        if(a.status().equals("STARTED") && now>=a.expiresAt())
            a=new Attempt(a.id(),a.setId(),a.version(),a.startedAt(),a.expiresAt(),"EXPIRED",null,null,null);
        return new View(a,now);
    }
    private ResponseStatusException conflict(String msg) { return new ResponseStatusException(HttpStatus.CONFLICT,msg); }
    public View start(String token,String id,String set) {
        String guest=GuestIdentity.hash(token); GuestIdentity.uuid(id); String version=quizzes.version(set);
        var existing=attempts.find(guest,id);
        if(existing.isPresent()) return existingStart(existing.get(),set);
        long now=clock.millis();
        var a=new Attempt(id,set,version,now,now+LIMIT_MS,"STARTED",null,null,null);
        try { attempts.start(guest,a); return view(a); }
        catch(TransactionCanceledException e) {
            return attempts.find(guest,id).map(v -> existingStart(v,set)).orElseThrow(() -> conflict("Active attempt already exists or write conflict; retry same ID"));
        }
    }
    private View existingStart(Attempt a,String set) {
        if(!a.setId().equals(set)) throw conflict("Attempt ID already used");
        return view(a);
    }
    public View get(String token,String id) {
        return view(require(GuestIdentity.hash(token),GuestIdentity.uuid(id)));
    }
    public record History(List<Attempt> items,String nextCursor) {}
    public History history(String subject,String cursor) {
        var page=attempts.history(GuestIdentity.hash(subject),cursor==null?null:GuestIdentity.uuid(cursor));
        return new History(page.items().stream().map(a->view(a).attempt()).toList(),page.nextCursor());
    }
    private Attempt require(String guest,String id) {
        return attempts.find(guest,id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Attempt not found"));
    }
    public View submit(String token,String id,Map<String,Integer> answers) {
        String guest=GuestIdentity.hash(token); GuestIdentity.uuid(id);
        for(int retry=0;retry<3;retry++) {
            var a=require(guest,id);
            if(a.status().equals("COMPLETED")) return view(a);
            long now=clock.millis();
            if(now>=a.expiresAt()) throw conflict("Attempt expired");
            var score=quizzes.score(a.setId(),answers,a.version());
            var writes=new ArrayList<>(attempts.finishWrites(guest,a,now,score.correct(),score.total()));
            ranking.bestWrite(a.setId(),guest,score.correct(),score.total(),Math.max(0,now-a.startedAt())).ifPresent(writes::add);
            try {
                attempts.commit(writes);
                return view(new Attempt(a.id(),a.setId(),a.version(),a.startedAt(),a.expiresAt(),"COMPLETED",score.correct(),score.total(),Math.max(0,now-a.startedAt())));
            } catch(TransactionCanceledException e) {
                // Re-read on a conditional race; no unbounded retry.
            }
        }
        var last=require(guest,id);
        if(last.status().equals("COMPLETED")) return view(last);
        throw conflict("Concurrent update; retry same attempt ID");
    }
}
