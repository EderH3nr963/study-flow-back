package com.example.demo.services;

import com.example.demo.dto.request.TopicRequestDTO;
import com.example.demo.dto.response.MoveResultDTO;
import com.example.demo.dto.response.TopicResponseDTO;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.TopicRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TopicServiceTest {

    @Mock
    private TopicRepository topicRepository;

    @Mock
    private SubjectRepository subjectRepository;

    @InjectMocks
    private TopicService topicService;

    private UserEntity user;
    private UUID subjectId;
    private SubjectEntity subject;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setId(UUID.randomUUID());
        subjectId = UUID.randomUUID();
        subject = new SubjectEntity();
        subject.setId(subjectId);
        subject.setUser(user);
        subject.setActive(true);
    }

    @Test
    void create_Success() {
        when(subjectRepository.findById(subjectId)).thenReturn(Optional.of(subject));

        TopicRequestDTO request = new TopicRequestDTO();
        request.setName("Funções");

        when(topicRepository.save(any(TopicEntity.class))).thenAnswer(invocation -> {
            TopicEntity entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });

        TopicResponseDTO response = topicService.create(user.getId(), subjectId, request);

        assertNotNull(response.getId());
        assertEquals("Funções", response.getName());
        assertEquals(subjectId, response.getSubjectId());
        assertEquals(0, response.getOrder());
    }

    @Test
    void create_WhenSubjectIdIsNull_ThrowsBusinessException() {
        assertThrows(BusinessException.class,
                () -> topicService.create(user.getId(), null, new TopicRequestDTO()));
        verifyNoInteractions(subjectRepository);
    }

    @Test
    void create_WhenSubjectIsArchived_ThrowsBusinessException() {
        subject.setActive(false);
        when(subjectRepository.findById(subjectId)).thenReturn(Optional.of(subject));

        TopicRequestDTO request = new TopicRequestDTO();
        request.setName("Funções");

        assertThrows(BusinessException.class,
                () -> topicService.create(user.getId(), subjectId, request));
        verify(topicRepository, never()).save(any());
    }

    @Test
    void update_WithBlankName_PreservesExistingName() {
        TopicEntity topic = new TopicEntity();
        topic.setId(UUID.randomUUID());
        topic.setSubject(subject);
        topic.setName("Nome Original");
        topic.setDescription("Desc antiga");

        when(topicRepository.findById(topic.getId())).thenReturn(Optional.of(topic));
        when(topicRepository.save(any(TopicEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        TopicResponseDTO updated = topicService.update(user.getId(), topic.getId(), "   ", "Nova desc");

        assertEquals("Nome Original", updated.getName());
        assertEquals("Nova desc", updated.getDescription());
    }

    @Test
    void move_WithNullOrOutOfBoundsTargetPosition_ClampsSafely() {
        TopicEntity t1 = new TopicEntity();
        t1.setId(UUID.randomUUID());
        t1.setSubject(subject);
        t1.setName("T1");
        t1.setOrder(0);

        TopicEntity t2 = new TopicEntity();
        t2.setId(UUID.randomUUID());
        t2.setSubject(subject);
        t2.setName("T2");
        t2.setOrder(1);

        when(topicRepository.findById(t1.getId())).thenReturn(Optional.of(t1));
        when(topicRepository.findBySubjectId(subjectId)).thenReturn(List.of(t1, t2));
        when(topicRepository.save(any(TopicEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        MoveResultDTO movedToEnd = topicService.move(user.getId(), t1.getId(), null);
        assertEquals(1, movedToEnd.getMoved().getOrder());

        MoveResultDTO clampedHigh = topicService.move(user.getId(), t1.getId(), 999);
        assertEquals(1, clampedHigh.getMoved().getOrder());
    }

    @Test
    void findSubject_NotFound_ThrowsResourceNotFoundException() {
        when(subjectRepository.findById(subjectId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                topicService.listRootsBySubject(user.getId(), subjectId));
    }

    @Test
    void findSubject_OtherUser_ThrowsForbiddenException() {
        UserEntity otherUser = new UserEntity();
        otherUser.setId(UUID.randomUUID());
        subject.setUser(otherUser);

        when(subjectRepository.findById(subjectId)).thenReturn(Optional.of(subject));

        assertThrows(ForbiddenException.class, () ->
                topicService.listRootsBySubject(user.getId(), subjectId));
    }
}
