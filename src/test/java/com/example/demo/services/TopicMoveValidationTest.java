package com.example.demo.services;

import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.TopicRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * Unit tests focused on the validation rules of the move operation.
 */
class TopicMoveValidationTest {

    @Mock
    private TopicRepository topicRepository;

    @Mock
    private SubjectRepository subjectRepository;

    @InjectMocks
    private TopicService topicService;

    private UserEntity owner;
    private SubjectEntity subjectA;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        owner = new UserEntity();
        owner.setId(UUID.randomUUID());

        subjectA = new SubjectEntity();
        subjectA.setId(UUID.randomUUID());
        subjectA.setUser(owner);
    }

    private TopicEntity mainTopic(SubjectEntity subject, String name, int order) {
        TopicEntity t = new TopicEntity();
        t.setId(UUID.randomUUID());
        t.setSubject(subject);
        t.setName(name);
        t.setOrder(order);
        return t;
    }

    @Test
    void move_TopicOfAnotherUser_ThrowsForbidden() {
        UserEntity stranger = new UserEntity();
        stranger.setId(UUID.randomUUID());

        TopicEntity topic = mainTopic(subjectA, "Tópico A", 0);
        topic.getSubject().setUser(stranger);

        when(topicRepository.findById(topic.getId())).thenReturn(Optional.of(topic));

        assertThrows(ForbiddenException.class, () ->
                topicService.move(owner.getId(), topic.getId(), 1));
    }

    @Test
    void move_NonExistentTopic_ThrowsResourceNotFound() {
        UUID missingId = UUID.randomUUID();
        when(topicRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                topicService.move(owner.getId(), missingId, 1));
    }
}