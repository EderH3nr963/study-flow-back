package com.example.demo.services;

import com.example.demo.dto.request.SubjectRequestDTO;
import com.example.demo.dto.response.SubjectResponseDTO;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.UserRepository;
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
class SubjectServiceTest {

    @Mock
    private SubjectRepository subjectRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private SubjectService subjectService;

    private UUID userId;
    private UserEntity user;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        user = new UserEntity();
        user.setId(userId);
    }

    @Test
    void list_ReturnsMappedSubjectsForUser() {
        SubjectEntity s = new SubjectEntity();
        s.setId(UUID.randomUUID());
        s.setUser(user);
        s.setName("História");
        s.setPriority(2);
        s.setActive(true);

        when(subjectRepository.findByUserIdWithTopics(userId)).thenReturn(List.of(s));

        List<SubjectResponseDTO> result = subjectService.list(userId);

        assertEquals(1, result.size());
        assertEquals("História", result.get(0).getName());
    }

    @Test
    void archive_SetsActiveFalseAndSaves() {
        UUID subjectId = UUID.randomUUID();
        SubjectEntity subject = new SubjectEntity();
        subject.setId(subjectId);
        subject.setUser(user);
        subject.setActive(true);

        when(subjectRepository.findById(subjectId)).thenReturn(Optional.of(subject));

        subjectService.archive(userId, subjectId);

        assertFalse(subject.getActive());
        verify(subjectRepository).save(subject);
    }

    @Test
    void archive_WhenOwnedByAnotherUser_ThrowsForbidden() {
        UUID subjectId = UUID.randomUUID();
        UserEntity other = new UserEntity();
        other.setId(UUID.randomUUID());

        SubjectEntity subject = new SubjectEntity();
        subject.setId(subjectId);
        subject.setUser(other);

        when(subjectRepository.findById(subjectId)).thenReturn(Optional.of(subject));

        assertThrows(ForbiddenException.class, () -> subjectService.archive(userId, subjectId));
        verify(subjectRepository, never()).save(any());
    }

    @Test
    void update_WhenSubjectNotFound_ThrowsResourceNotFound() {
        UUID subjectId = UUID.randomUUID();
        when(subjectRepository.findById(subjectId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> subjectService.update(userId, subjectId, new SubjectRequestDTO()));
    }
}
