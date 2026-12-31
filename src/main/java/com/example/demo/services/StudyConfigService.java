package com.example.demo.services;

import com.example.demo.dto.request.SubjectPriorityItemDTO;
import com.example.demo.dto.response.StudyConfigResponseDTO;
import com.example.demo.dto.response.SubjectSummaryDTO;
import com.example.demo.entities.StudyConfigEntity;
import com.example.demo.entities.SubjectEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ForbiddenException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.mapper.SubjectMapper;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.SubjectRepository;
import com.example.demo.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StudyConfigService {

    private final StudyConfigRepository configRepository;
    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public StudyConfigResponseDTO getStudyConfig(UUID userId) {
        StudyConfigEntity config = getOrCreateConfigEntity(userId);
        return toStudyConfigResponseDTO(userId, config);
    }

    @Transactional
    public StudyConfigResponseDTO updateStudyConfig(UUID userId, Integer subjectsPerDay, Integer reviewsPerDay,
                                                    Set<DayOfWeek> availableWeekDays,
                                                    Boolean weeklyMockEnabled, DayOfWeek weeklySimulationDay,
                                                    List<SubjectPriorityItemDTO> subjectPriorities) {
        StudyConfigEntity config = getOrCreateConfigEntity(userId);

        if (subjectsPerDay != null) {
            config.setSubjectsPerDay(subjectsPerDay);
        }

        if (reviewsPerDay != null) {
            if (reviewsPerDay < 1 || reviewsPerDay > 5) {
                throw new BusinessException("A quantidade de revisões por dia deve ser um valor entre 1 e 5");
            }
            config.setReviewsPerDay(reviewsPerDay);
        }

        if (availableWeekDays != null) {
            config.getAvailableWeekDays().clear();
            config.getAvailableWeekDays().addAll(availableWeekDays);
        }

        if (weeklyMockEnabled != null) {
            config.setWeeklyMockEnabled(weeklyMockEnabled);
        }

        if (weeklySimulationDay != null) {
            config.setWeeklySimulationDay(weeklySimulationDay);
        }

        if (subjectPriorities != null) {
            for (SubjectPriorityItemDTO item : subjectPriorities) {
                if (item == null || item.getId() == null) {
                    continue;
                }

                Integer priority = item.getPriority();
                if (priority == null || priority < 1 || priority > 3) {
                    throw new BusinessException("A prioridade deve ser um valor entre 1 e 3");
                }

                SubjectEntity subject = findAndVerifySubject(userId, item.getId());
                subject.setPriority(priority);
            }
        }

        StudyConfigEntity savedConfig = configRepository.save(config);
        return toStudyConfigResponseDTO(userId, savedConfig);
    }

    private StudyConfigEntity getOrCreateConfigEntity(UUID userId) {
        return configRepository.findByUserId(userId).orElseGet(() -> {
            StudyConfigEntity config = new StudyConfigEntity();
            config.setUser(userRepository.getReferenceById(userId));
            config.setSubjectsPerDay(3);
            config.setReviewsPerDay(3);
            config.setAvailableWeekDays(new HashSet<>(Arrays.asList(
                    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
            )));
            return configRepository.save(config);
        });
    }

    private StudyConfigResponseDTO toStudyConfigResponseDTO(UUID userId, StudyConfigEntity config) {
        List<SubjectSummaryDTO> subjects = subjectRepository.findByUserIdAndActiveTrue(userId).stream()
                .map(SubjectMapper::toSummaryDTO)
                .toList();

        return StudyConfigResponseDTO.builder()
                .subjectsPerDay(config.getSubjectsPerDay())
                .reviewsPerDay(config.getReviewsPerDay())
                .availableWeekDays(config.getAvailableWeekDays())
                .weeklyMockEnabled(config.getWeeklyMockEnabled())
                .weeklySimulationDay(config.getWeeklySimulationDay())
                .subjects(subjects)
                .build();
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
