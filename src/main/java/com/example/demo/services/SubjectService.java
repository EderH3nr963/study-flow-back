package com.example.demo.services;

import com.example.demo.dto.request.SubjectRequestDTO;
import com.example.demo.dto.response.SubjectResponseDTO;
import com.example.demo.mapper.SubjectMapper;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SubjectService {

    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<SubjectResponseDTO> list(UUID userId) {
        return subjectRepository.findByUserIdWithTopics(userId).stream()
                .map(SubjectMapper::toResponseDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public SubjectResponseDTO create(UUID userId, SubjectRequestDTO request) {
        SubjectEntity subject = SubjectMapper.toEntity(request);
        subject.setUser(userRepository.getReferenceById(userId));
        return SubjectMapper.toResponseDTO(subjectRepository.save(subject));
    }

    @Transactional
    public SubjectResponseDTO update(UUID userId, UUID id, SubjectRequestDTO request) {
        SubjectEntity subject = findAndVerifySubject(userId, id);
        SubjectMapper.updateEntityFromRequest(subject, request);
        return SubjectMapper.toResponseDTO(subjectRepository.save(subject));
    }

    @Transactional
    public void archive(UUID userId, UUID id) {
        SubjectEntity subject = findAndVerifySubject(userId, id);
        subject.setActive(false);
        subjectRepository.save(subject);
    }
    
    private SubjectEntity findAndVerifySubject(UUID userId, UUID subjectId) {
        SubjectEntity subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Matéria não encontrada"));
        if (!subject.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Acesso negado à matéria");
        }
        return subject;
    }
}
