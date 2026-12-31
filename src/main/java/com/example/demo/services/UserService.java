package com.example.demo.services;

import com.example.demo.dto.request.EditEmailRequestDTO;
import com.example.demo.dto.request.EmailVerificationDTO;
import com.example.demo.dto.request.EditNameRequestDTO;
import com.example.demo.dto.request.EditPasswordRequestDTO;
import com.example.demo.dto.request.TwoFactorDisableVerifyDTO;
import com.example.demo.dto.response.UserResponseDTO;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ConflictException;
import com.example.demo.exceptions.InternalServiceException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.services.VerificationCodeService.EmailChangeCodeData;
import com.example.demo.services.VerificationCodeService.TwoFactorCodeData;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final AuthSessionRepository authSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final VerificationCodeService verificationCodeService;
    

    public UserEntity getUserById(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Transactional(readOnly = true)
    public UserResponseDTO getCurrentUser(UUID userId) {
        UserEntity user = getUserById(userId);
        return UserResponseDTO.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .active(user.getActive())
                .twoFactorEnabled(user.getTwoFactorEnabled())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    public void requestEmailChange(UUID userId, EditEmailRequestDTO request) {
        UserEntity user = getUserById(userId);

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BusinessException("Senha atual incorreta");
        }

        String normalizedNewEmail = request.getNewEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedNewEmail)) {
            throw new BusinessException("E-mail já cadastrado por outro usuário");
        }

        String verificationCode = verificationCodeService.generateCode();
        verificationCodeService.saveEmailChangeCode(user.getId(), normalizedNewEmail, verificationCode);

        try {
            emailService.sendVerificationCode(user.getId(), normalizedNewEmail, verificationCode);
        } catch (Exception e) {
            verificationCodeService.invalidateEmailChangeCode(user.getId());
            throw new InternalServiceException("Erro ao enviar e-mail de verificação", e);
        }
    }

    @Transactional
    public void verifyEmailCode(UUID userId, EmailVerificationDTO verificationDTO) {
        UserEntity user = getUserById(userId);

        EmailChangeCodeData data = verificationCodeService.getEmailChangeCode(user.getId())
                .orElseThrow(() -> new BusinessException("Código inválido ou expirado"));

        if (data.attempts().get() >= VerificationCodeService.MAX_ATTEMPTS) {
            verificationCodeService.invalidateEmailChangeCode(user.getId());
            throw new BusinessException("Limite de tentativas excedido. Solicite um novo código.");
        }

        if (!verificationCodeService.matches(verificationDTO.getCode(), data.codeHash())) {
            data.attempts().incrementAndGet();
            throw new BusinessException("Código inválido ou expirado");
        }

        if (userRepository.existsByEmail(data.newEmail())) {
            verificationCodeService.invalidateEmailChangeCode(user.getId());
            throw new ConflictException("E-mail já cadastrado por outro usuário");
        }

        verificationCodeService.invalidateEmailChangeCode(user.getId());

        user.setEmail(data.newEmail());
        userRepository.save(user);
    }

    @Transactional
    public void updateName(UUID userId, EditNameRequestDTO request) {
        UserEntity user = getUserById(userId);
        user.setName(request.getName());
        userRepository.save(user);
    }

    @Transactional
    public void updatePassword(UUID userId, EditPasswordRequestDTO request) {
        UserEntity user = getUserById(userId);

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BusinessException("Senha atual incorreta");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        authSessionRepository.deleteByUserId(userId);
    }

    @Transactional
    public void enableTwoFactor(UUID userId) {
        UserEntity user = getUserById(userId);
        if (Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            throw new BusinessException("A autenticação em dois fatores já está ativada");
        }
        user.setTwoFactorEnabled(true);
        userRepository.save(user);
    }

    public void requestDisableTwoFactor(UUID userId) {
        UserEntity user = getUserById(userId);
        if (!Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            throw new BusinessException("A autenticação em dois fatores não está ativada");
        }

        String code = verificationCodeService.generateCode();
        verificationCodeService.saveTwoFactorDisableCode(user.getId(), code);

        try {
            emailService.sendDisableTwoFactorCode(user.getEmail(), code);
        } catch (RuntimeException e) {
            verificationCodeService.invalidateTwoFactorDisableCode(user.getId());
            throw e instanceof InternalServiceException ? e : new InternalServiceException("Erro ao enviar código de verificação", e);
        }
    }

    @Transactional
    public void verifyDisableTwoFactor(UUID userId, TwoFactorDisableVerifyDTO request) {
        UserEntity user = getUserById(userId);
        if (!Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            throw new BusinessException("A autenticação em dois fatores não está ativada");
        }

        TwoFactorCodeData data = verificationCodeService.getTwoFactorDisableCode(user.getId())
                .orElseThrow(() -> new BusinessException("Código inválido ou expirado"));

        if (data.attempts().get() >= VerificationCodeService.MAX_ATTEMPTS) {
            verificationCodeService.invalidateTwoFactorDisableCode(user.getId());
            throw new BusinessException("Limite de tentativas excedido. Solicite um novo código.");
        }

        if (!verificationCodeService.matches(request.getCode(), data.codeHash())) {
            data.attempts().incrementAndGet();
            throw new BusinessException("Código inválido ou expirado");
        }

        verificationCodeService.invalidateTwoFactorDisableCode(user.getId());

        user.setTwoFactorEnabled(false);
        userRepository.save(user);
    }
}