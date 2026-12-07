package com.quizarena.attempts.service;
import com.quizarena.attempts.model.Attempt;
import com.quizarena.attempts.repository.AttemptRepository;
import com.quizarena.leaderboard.repository.LeaderboardRepository;
import com.quizarena.quizzes.repository.QuizRepository;
import com.quizarena.quizzes.service.QuizService;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.springframework.web.server.ResponseStatusException;
class AttemptServiceTest {
    static final String TOKEN="9a2f1b3c-4d5e-4678-9abc-123456789abc", ID="5a2f1b3c-4d5e-4678-9abc-123456789abc";
    final AttemptRepository attempts=mock(AttemptRepository.class);
    final LeaderboardRepository ranking=mock(LeaderboardRepository.class);
    final Clock clock=Clock.fixed(Instant.ofEpochMilli(10000),ZoneOffset.UTC);
    final AttemptService service=new AttemptService(attempts,ranking,new QuizService(new QuizRepository()),clock);
    final String guest=GuestIdentity.hash(TOKEN);
    @Test void serverDefinesDeadline() {
        when(attempts.find(guest,ID)).thenReturn(Optional.empty());
        var view=service.start(TOKEN,ID,"aws-basics");
        assertEquals(130000,view.attempt().expiresAt());
        verify(attempts).start(eq(guest),any());
    }
    @Test void rejectsExpired() {
        when(attempts.find(guest,ID)).thenReturn(Optional.of(new Attempt(ID,"aws-basics","v1",0,9999,"STARTED",null,null,null)));
        assertThrows(ResponseStatusException.class,()->service.submit(TOKEN,ID,Map.of()));
        verify(attempts,never()).commit(any());
    }
    @Test void duplicateSubmitReturnsStoredResult() {
        when(attempts.find(guest,ID)).thenReturn(Optional.of(new Attempt(ID,"aws-basics","v1",0,9999,"COMPLETED",3,3,100L)));
        assertEquals(3,service.submit(TOKEN,ID,Map.of()).attempt().correct());
        verify(attempts,never()).commit(any());
    }
    @Test void validSubmissionCommitsOnce() {
        when(attempts.find(guest,ID)).thenReturn(Optional.of(new Attempt(ID,"aws-basics","v1",0,20000,"STARTED",null,null,null)));
        when(attempts.finishWrites(guest,new Attempt(ID,"aws-basics","v1",0,20000,"STARTED",null,null,null),10000,3,3)).thenReturn(List.of());
        when(ranking.bestWrite("aws-basics",guest,3,3,10000)).thenReturn(Optional.empty());
        assertEquals(3,service.submit(TOKEN,ID,Map.of("q1",1,"q2",0,"q3",2)).attempt().correct());
        verify(attempts).commit(anyList());
    }
    @Test void rankingOrdersScoreThenTime() {
        assertTrue(LeaderboardRepository.rank(3,999,"a").compareTo(LeaderboardRepository.rank(2,1,"b"))<0);
        assertTrue(LeaderboardRepository.rank(3,10,"a").compareTo(LeaderboardRepository.rank(3,11,"b"))<0);
    }
}
