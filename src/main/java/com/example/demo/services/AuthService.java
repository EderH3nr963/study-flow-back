package com.example.demo.services;

import com.example.demo.dto.response.AuthResponseDTO;
import com.example.demo.dto.response.AuthSessionResponseDTO;
import com.example.demo.dto.request.ForgotPasswordRequestDTO;
import com.example.demo.dto.request.LoginRequestDTO;
import com.example.demo.dto.request.ResetPasswordRequestDTO;
import com.example.demo.dto.request.TwoFactorRequestDTO;
import com.example.demo.dto.request.RegisterRequestDTO;
import com.example.demo.dto.request.VerifyRegistrationRequestDTO;
import com.example.demo.entities.StudyConfigEntity;
import com.example.demo.entities.AuthSessionEntity;
import com.example.demo.entities.UserEntity;
import com.example.demo.exceptions.BusinessException;
import com.example.demo.exceptions.ConflictException;
import com.example.demo.exceptions.InternalServiceException;
import com.example.demo.exceptions.ResourceNotFoundException;
import com.example.demo.exceptions.UnauthorizedException;
import com.example.demo.mapper.UserMapper;
import com.example.demo.repositories.AuthSessionRepository;
import com.example.demo.repositories.StudyConfigRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.security.ClientIpResolver;
import com.example.demo.security.JwtService;
import com.example.demo.services.VerificationCodeService.PasswordResetTokenData;
import com.example.demo.services.VerificationCodeService.RegistrationCodeData;
import com.example.demo.services.VerificationCodeService.TwoFactorCodeData;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final AuthSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SubjectService subjectService;
    private final StudyConfigRepository configRepository;
    private final VerificationCodeService verificationCodeService;
    private final EmailService emailService;
    private final ClientIpResolver clientIpResolver;

    @Value("${app.frontend.url:http://localhost:3000}")
    private String frontendUrl = "http://localhost:3000";

    public void register(RegisterRequestDTO request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException("As senhas não coincidem");
        }

        String normalizedEmail = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("E-mail já cadastrado");
        }

        String code = verificationCodeService.generateCode();
        String passwordHash = passwordEncoder.encode(request.getPassword());

        verificationCodeService.saveRegistrationCode(
                normalizedEmail,
                request.getName(),
                passwordHash,
                code
        );

        try {
            emailService.sendRegistrationCode(normalizedEmail, code);
        } catch (RuntimeException e) {
            verificationCodeService.invalidateRegistrationCode(normalizedEmail);
            throw e instanceof InternalServiceException ? e : new InternalServiceException("Erro ao enviar código de verificação", e);
        }
    }

    @Transactional
    public void verifyRegistration(VerifyRegistrationRequestDTO request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        RegistrationCodeData data = verificationCodeService.getRegistrationCode(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Código de verificação não encontrado ou expirado"));

        if (data.attempts().get() >= VerificationCodeService.MAX_ATTEMPTS) {
            verificationCodeService.invalidateRegistrationCode(normalizedEmail);
            throw new UnauthorizedException("Limite de tentativas excedido. Solicite um novo código.");
        }

        if (!verificationCodeService.matches(request.getCode(), data.codeHash())) {
            data.attempts().incrementAndGet();
            throw new UnauthorizedException("Código de verificação inválido");
        }

        if (userRepository.existsByEmail(data.email())) {
            verificationCodeService.invalidateRegistrationCode(normalizedEmail);
            throw new ConflictException("E-mail já cadastrado");
        }

        verificationCodeService.invalidateRegistrationCode(normalizedEmail);

        UserEntity user = new UserEntity();
        user.setName(data.name());
        user.setEmail(data.email());
        user.setPassword(data.passwordHash());
        user.setActive(true);
        user.setVersion(1);
        userRepository.save(user);

        StudyConfigEntity config = new StudyConfigEntity();
        config.setUser(user);
        config.setSubjectsPerDay(3);
        config.setReviewsPerDay(3);
        config.setAvailableWeekDays(new HashSet<>(Arrays.asList(
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
        )));
        configRepository.save(config);
    }

    @Transactional
    public AuthResponseDTO login(LoginRequestDTO request, HttpServletRequest httpRequest, HttpServletResponse response) {
        UserEntity user = userRepository.findByEmail(normalizeEmail(request.getEmail()))
                .orElseThrow(() -> new UnauthorizedException("Credenciais inválidas"));

        if (!user.getActive()) {
            throw new UnauthorizedException("Usuário inativo");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new UnauthorizedException("Credenciais inválidas");
        }

        if (Boolean.TRUE.equals(user.getTwoFactorEnabled())) {
            generateAndSendTwoFactorCode(user);
            return AuthResponseDTO.builder()
                    .twoFactorRequired(true)
                    .build();
        }

        return finalizeLogin(user, httpRequest, response);
    }

    @Transactional
    public AuthResponseDTO verifyTwoFactor(TwoFactorRequestDTO request, HttpServletRequest httpRequest, HttpServletResponse response) {
        UserEntity user = userRepository.findByEmail(normalizeEmail(request.getEmail()))
                .orElseThrow(() -> new UnauthorizedException("Credenciais inválidas"));
        
        if (!user.getActive()) {
            throw new UnauthorizedException("Usuário inativo");
        }
        
        TwoFactorCodeData codeData = verificationCodeService.getTwoFactorCode(user.getId())
                .orElseThrow(() -> new UnauthorizedException("Código de verificação não encontrado ou expirado"));

        if (codeData.attempts().get() >= VerificationCodeService.MAX_ATTEMPTS) {
            verificationCodeService.invalidateTwoFactorCode(user.getId());
            throw new UnauthorizedException("Limite de tentativas excedido. Solicite um novo código.");
        }

        if (!verificationCodeService.matches(request.getCode(), codeData.codeHash())) {
            codeData.attempts().incrementAndGet();
            throw new UnauthorizedException("Código de verificação inválido");
        }

        verificationCodeService.invalidateTwoFactorCode(user.getId());

        return finalizeLogin(user, httpRequest, response);
    }

    private void generateAndSendTwoFactorCode(UserEntity user) {
        String code = verificationCodeService.generateCode();

        verificationCodeService.saveTwoFactorCode(user.getId(), code);

        try {
            emailService.sendTwoFactorCode(user.getEmail(), code);
        } catch (RuntimeException e) {
            verificationCodeService.invalidateTwoFactorCode(user.getId());
            throw e instanceof InternalServiceException ? e : new InternalServiceException("Erro ao enviar código de verificação", e);
            
        }
    }

    private AuthResponseDTO finalizeLogin(UserEntity user, HttpServletRequest httpRequest, HttpServletResponse response) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getVersion());
        String refreshToken = jwtService.generateRefreshToken(user.getId(), user.getVersion());
        String userAgent = extractUserAgent(httpRequest);

        AuthSessionEntity session = new AuthSessionEntity();
        session.setUser(user);
        session.setRefreshTokenHash(hashToken(refreshToken));
        session.setExpiresAt(LocalDateTime.now().plusDays(7));
        session.setRevoked(false);
        session.setUserAgent(userAgent);
        session.setDeviceType(resolveDeviceType(userAgent));
        session.setLocation(resolveLocation(httpRequest));
        session.setLoginAt(LocalDateTime.now());
        sessionRepository.save(session);

        long accessMaxAgeSeconds = jwtService.getExpirationSeconds();
        addCookie(response, "access_token", accessToken, (int) accessMaxAgeSeconds);
        addCookie(response, "refresh_token", refreshToken, 7 * 24 * 60 * 60);

        return AuthResponseDTO.builder()
                .tokenType("Bearer")
                .expiresIn(accessMaxAgeSeconds)
                .userInfo(UserMapper.toUserInfoDTO(user))
                .twoFactorRequired(false)
                .build();
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public void refresh(HttpServletRequest request, HttpServletResponse response) {
        String refreshToken = extractCookie(request, "refresh_token");
        if (refreshToken == null || !jwtService.validateToken(refreshToken)) {
            throw new UnauthorizedException("Refresh token inválido ou ausente");
        }

        String hash = hashToken(refreshToken);
        AuthSessionEntity session = sessionRepository.findByRefreshTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("Sessão não encontrada"));

        UserEntity user = session.getUser();
        Integer tokenVersion = jwtService.extractVersion(refreshToken);

        if (session.getRevoked()
                || session.getExpiresAt().isBefore(LocalDateTime.now())
                || tokenVersion == null
                || !tokenVersion.equals(user.getVersion())) {
            sessionRepository.deleteByUserId(user.getId());
            throw new UnauthorizedException("Sessão comprometida ou expirada");
        }

        session.setRevoked(true);
        sessionRepository.save(session);

        String newAccessToken = jwtService.generateAccessToken(user.getId(), user.getVersion());
        String newRefreshToken = jwtService.generateRefreshToken(user.getId(), user.getVersion());
        String requestUserAgent = extractUserAgent(request);
        String effectiveUserAgent = requestUserAgent != null ? requestUserAgent : session.getUserAgent();

        AuthSessionEntity newSession = new AuthSessionEntity();
        newSession.setUser(user);
        newSession.setRefreshTokenHash(hashToken(newRefreshToken));
        newSession.setExpiresAt(LocalDateTime.now().plusDays(7));
        newSession.setRevoked(false);
        newSession.setUserAgent(effectiveUserAgent);
        newSession.setDeviceType(resolveDeviceType(effectiveUserAgent));
        newSession.setLocation(request != null ? resolveLocation(request) : session.getLocation());
        newSession.setLoginAt(session.getLoginAt() != null ? session.getLoginAt() : session.getCreatedAt());
        sessionRepository.save(newSession);

        addCookie(response, "access_token", newAccessToken, 24 * 60 * 60);
        addCookie(response, "refresh_token", newRefreshToken, 7 * 24 * 60 * 60);
    }

    @Transactional(readOnly = true)
    public List<AuthSessionResponseDTO> getUserSessions(UUID userId, HttpServletRequest request) {
        String currentTokenHash = extractCurrentRefreshTokenHash(request);
        return sessionRepository.findActiveSessionsByUserId(userId, LocalDateTime.now())
                .stream()
                .map(session -> toSessionResponseDTO(session, currentTokenHash))
                .toList();
    }

    @Transactional(readOnly = true)
    public AuthSessionResponseDTO getUserSession(UUID userId, UUID sessionId, HttpServletRequest request) {
        String currentTokenHash = extractCurrentRefreshTokenHash(request);
        AuthSessionEntity session = sessionRepository.findByIdAndUserId(sessionId, userId)
                .filter(s -> !Boolean.TRUE.equals(s.getRevoked()) && s.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ResourceNotFoundException("Sessão não encontrada"));
        return toSessionResponseDTO(session, currentTokenHash);
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId, HttpServletRequest request, HttpServletResponse response) {
        AuthSessionEntity session = sessionRepository.findByIdAndUserId(sessionId, userId)
                .filter(s -> !Boolean.TRUE.equals(s.getRevoked()) && s.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ResourceNotFoundException("Sessão não encontrada"));

        session.setRevoked(true);
        sessionRepository.save(session);

        String currentTokenHash = extractCurrentRefreshTokenHash(request);
        if (currentTokenHash != null && currentTokenHash.equals(session.getRefreshTokenHash())) {
            clearCookie(response, "access_token");
            clearCookie(response, "refresh_token");
        }
    }

    @Transactional
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        String refreshToken = extractCookie(request, "refresh_token");
        if (refreshToken != null) {
            String hash = hashToken(refreshToken);
            sessionRepository.findByRefreshTokenHash(hash).ifPresent(session -> {
                session.setRevoked(true);
                sessionRepository.save(session);
            });
        }
        clearCookie(response, "access_token");
        clearCookie(response, "refresh_token");
    }

    public void requestPasswordReset(ForgotPasswordRequestDTO request) {
        userRepository.findByEmail(normalizeEmail(request.getEmail()))
                .filter(user -> Boolean.TRUE.equals(user.getActive()))
                .ifPresent(user -> {
                    String rawToken = verificationCodeService.createPasswordResetToken(user.getId(), user.getEmail());
                    String baseUrl = frontendUrl.endsWith("/")
                            ? frontendUrl.substring(0, frontendUrl.length() - 1)
                            : frontendUrl;
                    String resetLink = baseUrl + "/reset-password#token=" + rawToken;
                    try {
                        emailService.sendPasswordResetLink(user.getEmail(), resetLink);
                    } catch (RuntimeException e) {
                        verificationCodeService.invalidatePasswordResetToken(rawToken);
                        throw e instanceof InternalServiceException ? e : new InternalServiceException("Erro ao enviar link de redefinição de senha", e);
                    }
                });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequestDTO request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException("As senhas não coincidem");
        }

        PasswordResetTokenData tokenData = verificationCodeService.getPasswordResetToken(request.getToken())
                .orElseThrow(() -> new UnauthorizedException("Link de redefinição inválido ou expirado"));

        UserEntity user = userRepository.findById(tokenData.userId())
                .orElseThrow(() -> new UnauthorizedException("Usuário não encontrado"));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new UnauthorizedException("Usuário inativo");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        sessionRepository.deleteByUserId(user.getId());
        verificationCodeService.invalidatePasswordResetToken(request.getToken());
    }

    @Transactional
    public void logoutAll(UUID userId, HttpServletResponse response) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Usuário não encontrado"));

        sessionRepository.deleteByUserId(userId);

        user.setVersion((user.getVersion() == null ? 1 : user.getVersion()) + 1);
        userRepository.save(user);

        clearCookie(response, "access_token");
        clearCookie(response, "refresh_token");
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private void addCookie(HttpServletResponse response, String name, String value, int maxAgeSecs) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(true)
                .path("/")
                .maxAge(maxAgeSecs)
                .sameSite("None")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void clearCookie(HttpServletResponse response, String name) {
        ResponseCookie cookie = ResponseCookie.from(name, "")
                .httpOnly(true)
                .path("/")
                .maxAge(0)
                .secure(true)
                .sameSite("None")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String extractCookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) return null;
        return Arrays.stream(request.getCookies())
                .filter(c -> name.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElse(null);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedhash = digest.digest(token.getBytes());
            return HexFormat.of().formatHex(encodedhash);
        } catch (NoSuchAlgorithmException e) {
            throw new InternalServiceException("Erro ao gerar hash do token", e);
        }
    }

    private AuthSessionResponseDTO toSessionResponseDTO(AuthSessionEntity session, String currentTokenHash) {
        LocalDateTime effectiveLoginAt = session.getLoginAt() != null ? session.getLoginAt() : session.getCreatedAt();
        boolean isCurrent = currentTokenHash != null && currentTokenHash.equals(session.getRefreshTokenHash());
        return AuthSessionResponseDTO.builder()
                .id(session.getId())
                .location(session.getLocation())
                .loginAt(effectiveLoginAt)
                .deviceType(session.getDeviceType())
                .userAgent(session.getUserAgent())
                .expiresAt(session.getExpiresAt())
                .createdAt(session.getCreatedAt())
                .current(isCurrent)
                .build();
    }

    private String extractCurrentRefreshTokenHash(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String refreshToken = extractCookie(request, "refresh_token");
        return refreshToken != null ? hashToken(refreshToken) : null;
    }

    private String extractUserAgent(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null || userAgent.isBlank()) {
            return null;
        }
        String trimmed = userAgent.trim();
        return trimmed.length() > 255 ? trimmed.substring(0, 255) : trimmed;
    }

    private String resolveDeviceType(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "Desconhecido";
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("ipad") || ua.contains("tablet") || (ua.contains("android") && !ua.contains("mobile"))) {
            return "Tablet";
        }
        if (ua.contains("mobi") || ua.contains("iphone") || ua.contains("android") || ua.contains("windows phone")) {
            return "Mobile";
        }
        if (ua.contains("windows") || ua.contains("macintosh") || ua.contains("mac os")
                || ua.contains("linux") || ua.contains("x11") || ua.contains("cros")) {
            return "Desktop";
        }
        return "Desconhecido";
    }

    private String resolveLocation(HttpServletRequest request) {
        if (request == null) {
            return "Desconhecido";
        }

        String geoLocation = firstNonBlankGeo(
                request.getHeader("CF-IPCity"), request.getHeader("CF-IPCountry"),
                request.getHeader("X-Vercel-IP-City"), request.getHeader("X-Vercel-IP-Country"),
                request.getHeader("X-AppEngine-City"), request.getHeader("X-AppEngine-Country")
        );
        if (geoLocation != null) {
            return geoLocation;
        }

        String clientIp = clientIpResolver != null ? clientIpResolver.resolveClientIp(request) : request.getRemoteAddr();
        if (clientIp == null || clientIp.isBlank() || "unknown".equalsIgnoreCase(clientIp)) {
            return "Desconhecido";
        }
        if ("127.0.0.1".equals(clientIp) || "::1".equals(clientIp) || "0:0:0:0:0:0:0:1".equals(clientIp)) {
            return "Localhost";
        }
        if (isPrivateIp(clientIp)) {
            return "Rede local (" + clientIp + ")";
        }
        return "IP " + clientIp;
    }

    private String firstNonBlankGeo(String... cityCountryPairs) {
        for (int i = 0; i + 1 < cityCountryPairs.length; i += 2) {
            String city = cityCountryPairs[i];
            String country = cityCountryPairs[i + 1];
            boolean hasCity = city != null && !city.isBlank();
            boolean hasCountry = country != null && !country.isBlank() && !"XX".equalsIgnoreCase(country);
            if (hasCity && hasCountry) {
                return city.trim() + ", " + country.trim();
            }
            if (hasCountry) {
                return country.trim();
            }
            if (hasCity) {
                return city.trim();
            }
        }
        return null;
    }

    private boolean isPrivateIp(String ip) {
        if (ip.startsWith("10.") || ip.startsWith("192.168.")) {
            return true;
        }
        if (ip.startsWith("172.")) {
            String[] parts = ip.split("\\.");
            if (parts.length >= 2) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    return second >= 16 && second <= 31;
                } catch (NumberFormatException ignored) {
                    return false;
                }
            }
        }
        return false;
    }
}
