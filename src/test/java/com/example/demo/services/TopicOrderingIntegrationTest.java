package com.example.demo.services;

import com.example.demo.dto.request.TopicRequestDTO;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.TopicRepository;
import com.example.demo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests exercising the real persistence layer for topic ordering.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class TopicOrderingIntegrationTest {

    @Autowired
    private TopicService topicService;

    @Autowired
    private TopicRepository topicRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private UserRepository userRepository;

    private UserEntity user;
    private SubjectEntity subject;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setName("Usuário Teste");
        user.setEmail("user-" + UUID.randomUUID() + "@test.com");
        user.setPassword("hash");
        user.setActive(true);
        user = userRepository.save(user);

        subject = new SubjectEntity();
        subject.setUser(user);
        subject.setName("Matéria");
        subject.setPriority(3);
        subject.setActive(true);
        subject = subjectRepository.save(subject);
    }

    private TopicEntity createTopic(String name, int order) {
        TopicEntity t = new TopicEntity();
        t.setSubject(subject);
        t.setName(name);
        t.setOrder(order);
        t.setActive(true);
        return topicRepository.save(t);
    }

    private List<TopicEntity> roots() {
        return topicRepository.findBySubjectId(subject.getId());
    }

    @Test
    void reorderTopicsWithinSubject() {
        TopicEntity a = createTopic("A", 0);
        TopicEntity b = createTopic("B", 1);
        TopicEntity c = createTopic("C", 2);

        // Move C to position 1 (first slot)
        topicService.move(user.getId(), c.getId(), 1);

        assertEquals(List.of(c.getId(), a.getId(), b.getId()), orderedRootIds());
        assertSequentialPositions();
    }

    @Test
    void editNameDoesNotChangeOrdering() {
        TopicEntity a = createTopic("A", 0);
        createTopic("B", 1);
        createTopic("C", 2);

        topicService.update(user.getId(), a.getId(), "A renomeado", "desc");

        TopicEntity reloaded = topicRepository.findById(a.getId()).orElseThrow();
        assertEquals("A renomeado", reloaded.getName());
        assertEquals(0, reloaded.getOrder());
        assertSequentialPositions();
    }

    @Test
    void positionsConsistentAfterCreation() {
        topicService.create(user.getId(), subject.getId(), request("A"));
        topicService.create(user.getId(), subject.getId(), request("B"));

        assertEquals(2, roots().size());
        assertSequentialPositions();
    }

    @Test
    void positionsConsistentAfterDeletion() {
        TopicEntity a = createTopic("A", 0);
        TopicEntity b = createTopic("B", 1);
        TopicEntity c = createTopic("C", 2);

        topicService.delete(user.getId(), b.getId());

        List<TopicEntity> remaining = roots();
        assertEquals(2, remaining.size());
        assertSequentialPositions();
        assertEquals(List.of(a.getId(), c.getId()), orderedRootIds());
    }

    private TopicRequestDTO request(String name) {
        TopicRequestDTO r = new TopicRequestDTO();
        r.setName(name);
        r.setSubjectId(subject.getId());
        return r;
    }

    private List<UUID> orderedRootIds() {
        return roots().stream()
                .sorted(java.util.Comparator.comparingInt(t -> t.getOrder() != null ? t.getOrder() : Integer.MAX_VALUE))
                .map(TopicEntity::getId)
                .toList();
    }

    private void assertSequentialPositions() {
        List<TopicEntity> roots = roots().stream()
                .sorted(java.util.Comparator.comparingInt(t -> t.getOrder() != null ? t.getOrder() : Integer.MAX_VALUE))
                .toList();
        for (int i = 0; i < roots.size(); i++) {
            assertEquals(i, roots.get(i).getOrder(), "topic positions must be sequential from 0");
        }
    }
}