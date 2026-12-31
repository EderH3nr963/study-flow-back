package com.example.demo.services;

import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.TopicRepository;
import com.example.demo.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ensures that concurrent move operations on the same subject do not corrupt ordering
 * (positions must always remain a valid, gap-free permutation).
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
class TopicMoveConcurrencyTest {

    @Autowired
    private TopicService topicService;

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void concurrentMovesKeepOrderingConsistent() throws Exception {
        UserEntity user = new UserEntity();
        user.setName("Conc");
        user.setEmail("conc-" + UUID.randomUUID() + "@test.com");
        user.setPassword("hash");
        user.setActive(true);
        user = userRepository.save(user);

        SubjectEntity subject = new SubjectEntity();
        subject.setUser(user);
        subject.setName("Concorrência");
        subject.setPriority(3);
        subject.setActive(true);
        subject = subjectRepository.save(subject);

        int total = 5;
        List<TopicEntity> topics = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            TopicEntity t = new TopicEntity();
            t.setSubject(subject);
            t.setName("T" + i);
            t.setOrder(i);
            t.setActive(true);
            topics.add(topicRepository.save(t));
        }

        final UUID userId = user.getId();
        final UUID lastId = topics.get(total - 1).getId();
        final UUID firstId = topics.get(0).getId();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CyclicBarrier barrier = new CyclicBarrier(2);
        AtomicInteger successes = new AtomicInteger(0);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        try {
            Future<?> f1 = pool.submit(() -> executeConcurrentMove(barrier, () -> {
                topicService.move(userId, lastId, 1);
                successes.incrementAndGet();
            }, errors));
            Future<?> f2 = pool.submit(() -> executeConcurrentMove(barrier, () -> {
                topicService.move(userId, firstId, total);
                successes.incrementAndGet();
            }, errors));

            f1.get(30, TimeUnit.SECONDS);
            f2.get(30, TimeUnit.SECONDS);
            pool.shutdown();

            assertTrue(errors.isEmpty(), () -> "Erros inesperados na concorrência: " + errors);
            assertTrue(successes.get() >= 1, "Ao menos uma operação de movimentação deve concluir com sucesso");

            List<TopicEntity> reloaded = topicRepository.findBySubjectId(subject.getId());
            assertEquals(total, reloaded.size());

            Set<Integer> positions = reloaded.stream()
                    .map(TopicEntity::getOrder)
                    .collect(Collectors.toSet());
            Set<Integer> expected = java.util.stream.IntStream.range(0, total).boxed().collect(Collectors.toSet());
            assertEquals(expected, positions, "ordering must remain a gap-free permutation after concurrent moves");
        } finally {
            pool.shutdownNow();
            topicRepository.deleteAll(topicRepository.findBySubjectId(subject.getId()));
            subjectRepository.deleteById(subject.getId());
            userRepository.deleteById(user.getId());
        }
    }

    private void executeConcurrentMove(CyclicBarrier barrier, Runnable action, List<Throwable> errors) {
        try {
            barrier.await(5, TimeUnit.SECONDS);
            action.run();
        } catch (Throwable t) {
            errors.add(t);
        }
    }
}