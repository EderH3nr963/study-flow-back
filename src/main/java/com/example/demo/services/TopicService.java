package com.example.demo.services;

import com.example.demo.dto.response.MoveResultDTO;
import com.example.demo.dto.request.TopicRequestDTO;
import com.example.demo.dto.response.TopicResponseDTO;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.entities.TopicEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.mapper.TopicMapper;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.TopicRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TopicService {

    private final TopicRepository topicRepository;
    private final SubjectRepository subjectRepository;

    public TopicService(TopicRepository topicRepository, SubjectRepository subjectRepository) {
        this.topicRepository = topicRepository;
        this.subjectRepository = subjectRepository;
    }

    @Transactional
    public TopicResponseDTO create(UUID userId, UUID subjectId, TopicRequestDTO request) {
        if (subjectId == null) {
            throw new BusinessException("A matéria é obrigatória");
        }
        SubjectEntity subject = findAndVerifySubject(userId, subjectId);
        if (!Boolean.TRUE.equals(subject.getActive())) {
            throw new BusinessException("Não é possível criar tópicos em uma matéria arquivada");
        }
        lockSubject(subjectId);

        TopicEntity topic = TopicMapper.toEntity(request);
        topic.setSubject(subject);

        positionAtEnd(topic);

        TopicEntity saved = topicRepository.save(topic);
        return TopicMapper.toResponseDTO(saved);
    }

    @Transactional
    public TopicResponseDTO update(UUID userId, UUID topicId, String name, String description) {
        TopicEntity topic = findAndVerifyTopic(userId, topicId);
        if (name != null && !name.isBlank()) {
            topic.setName(name);
        }
        if (description != null) {
            topic.setDescription(description);
        }
        return TopicMapper.toResponseDTO(topicRepository.save(topic));
    }

    @Transactional
    public MoveResultDTO move(UUID userId, UUID topicId, Integer targetPosition) {
        TopicEntity topic = findAndVerifyTopic(userId, topicId);
        lockSubject(topic.getSubject().getId());

        List<TopicEntity> scope = loadScopeExcluding(topic.getSubject().getId(), topicId);

        insertAt(scope, topic, targetPosition);
        applyPositions(scope);

        topicRepository.save(topic);

        return MoveResultDTO.builder()
                .moved(TopicMapper.toResponseDTO(topic))
                .sourceScope(scope.stream().map(TopicMapper::toResponseDTO).collect(Collectors.toList()))
                .targetScope(scope.stream().map(TopicMapper::toResponseDTO).collect(Collectors.toList()))
                .build();
    }

    @Transactional(readOnly = true)
    public List<TopicResponseDTO> listRootsBySubject(UUID userId, UUID subjectId) {
        findAndVerifySubject(userId, subjectId);
        List<TopicEntity> roots = new ArrayList<>(topicRepository.findBySubjectId(subjectId));
        roots.sort(Comparator.comparingInt(t -> t.getOrder() != null ? t.getOrder() : Integer.MAX_VALUE));
        return roots.stream().map(TopicMapper::toResponseDTO).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TopicResponseDTO> listTreeBySubject(UUID userId, UUID subjectId) {
        return listRootsBySubject(userId, subjectId);
    }

    @Transactional
    public void delete(UUID userId, UUID topicId) {
        TopicEntity topic = findAndVerifyTopic(userId, topicId);
        lockSubject(topic.getSubject().getId());

        List<TopicEntity> scope = loadScopeExcluding(topic.getSubject().getId(), topicId);
        applyPositions(scope);

        topicRepository.delete(topic);
    }

    private List<TopicEntity> loadScopeExcluding(UUID subjectId, UUID excludedTopicId) {
        List<TopicEntity> scope = new ArrayList<>(topicRepository.findBySubjectId(subjectId));
        scope.removeIf(t -> t.getId().equals(excludedTopicId));
        return scope;
    }

    private void insertAt(List<TopicEntity> scope, TopicEntity topic, Integer targetPosition) {
        int position = targetPosition == null
                ? scope.size()
                : Math.max(0, Math.min(targetPosition - 1, scope.size()));
        scope.add(position, topic);
    }

    private void applyPositions(List<TopicEntity> scope) {
        for (int i = 0; i < scope.size(); i++) {
            TopicEntity t = scope.get(i);
            t.setOrder(i);
        }
    }

    private void positionAtEnd(TopicEntity topic) {
        int count = topicRepository.findBySubjectId(topic.getSubject().getId()).size();
        topic.setOrder(count);
    }

    private void lockSubject(UUID subjectId) {
        subjectRepository.findByIdForUpdate(subjectId);
    }

    private SubjectEntity findAndVerifySubject(UUID userId, UUID subjectId) {
        SubjectEntity subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResourceNotFoundException("Matéria não encontrada"));
        if (!subject.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Acesso negado à matéria");
        }
        return subject;
    }

    private TopicEntity findAndVerifyTopic(UUID userId, UUID topicId) {
        TopicEntity topic = topicRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("Tópico não encontrado"));
        if (!topic.getSubject().getUser().getId().equals(userId)) {
            throw new ForbiddenException("Acesso negado ao tópico");
        }
        return topic;
    }
}