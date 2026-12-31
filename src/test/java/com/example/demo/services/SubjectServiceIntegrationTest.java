package com.example.demo.services;

import com.example.demo.dto.request.SubjectRequestDTO;
import com.example.demo.dto.response.SubjectResponseDTO;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
class SubjectServiceIntegrationTest {

    @Autowired
    private SubjectService subjectService;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private UserRepository userRepository;

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = createUser("user-" + UUID.randomUUID() + "@test.com");
    }

    private UserEntity createUser(String email) {
        UserEntity u = new UserEntity();
        u.setName("Usuário Teste");
        u.setEmail(email);
        u.setPassword("hash");
        u.setActive(true);
        return userRepository.saveAndFlush(u);
    }

    private SubjectRequestDTO request(String name) {
        SubjectRequestDTO request = new SubjectRequestDTO();
        request.setName(name);
        request.setDescription("descrição");
        return request;
    }

    @Test
    void createSubjectUsesDefaultNormalPriority() {
        SubjectResponseDTO response = subjectService.create(user.getId(), request("Matemática"));

        assertEquals(2, response.getPriority());
        SubjectEntity persisted = subjectRepository.findById(response.getId()).orElseThrow();
        assertEquals(2, persisted.getPriority());
    }

    @Test
    void updateSubjectDoesNotChangePriority() {
        SubjectEntity subject = subjectRepository.saveAndFlush(createSubject("Matemática", 3));

        subjectService.update(user.getId(), subject.getId(), request("Matemática Atualizada"));

        SubjectEntity updated = subjectRepository.findById(subject.getId()).orElseThrow();
        assertEquals("Matemática Atualizada", updated.getName());
        assertEquals(3, updated.getPriority());
    }

    private SubjectEntity createSubject(String name, int priority) {
        return createSubject(user, name, priority);
    }

    private SubjectEntity createSubject(UserEntity owner, String name, int priority) {
        SubjectEntity subject = new SubjectEntity();
        subject.setUser(owner);
        subject.setName(name);
        subject.setPriority(priority);
        subject.setActive(true);
        return subject;
    }
}
