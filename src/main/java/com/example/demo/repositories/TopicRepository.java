package com.example.demo.repositories;

import com.example.demo.entities.TopicEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface TopicRepository extends JpaRepository<TopicEntity, UUID> {
    List<TopicEntity> findBySubjectId(UUID subjectId);
}
