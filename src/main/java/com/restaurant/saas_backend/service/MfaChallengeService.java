package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.model.MfaChallenge;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.MfaChallengeRepository;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class MfaChallengeService {

    private static final int TTL_MINUTES = 5;
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_RESENDS = 3;
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);

    private final SecureRandom secureRandom = new SecureRandom();
    private final MfaChallengeRepository repository;
    private final List<OtpSender> senders;
    private final byte[] otpPepper;
    @Setter
    @Getter
    private User user;

    public MfaChallengeService(
            MfaChallengeRepository repository,
            List<OtpSender> senders,
            @Value("${security.otp.pepper}") String otpPepper) {
        this.repository = repository;
        this.senders = senders;
        this.otpPepper = otpPepper.getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public MfaChallenge createAndSend(User user, MfaChallenge.Channel channel) {
        validateDestination(user, channel);

        String rawCode = generateSixDigitCode();
        Instant now = Instant.now();

        MfaChallenge challenge = new MfaChallenge();
        challenge.setChallengeId(UUID.randomUUID().toString());
        challenge.setUser(user);
        challenge.setChannel(channel);
        challenge.setCodeHash(hashCode(challenge.getChallengeId(), rawCode));
        challenge.setExpiresAt(now.plusSeconds(TTL_MINUTES * 60L));
        challenge.setLastSentAt(now);
        challenge.setAttempts(0);
        challenge.setResendCount(0);
        challenge.setConsumed(false);

        repository.save(challenge);
        dispatch(user, channel, rawCode);
        return challenge;
    }

    @Transactional(noRollbackFor = InvalidInputException.class)
    public User verifyAndConsume(String challengeId, String rawCode) {
        MfaChallenge challenge = repository.findByChallengeId(challengeId)
                .orElseThrow(() -> new InvalidInputException("Invalid or expired verification challenge"));

        Instant now = Instant.now();
        if (challenge.isConsumed() || now.isAfter(challenge.getExpiresAt())) {
            throw new InvalidInputException("Verification challenge has expired");
        }
        if (challenge.getAttempts() >= MAX_ATTEMPTS) {
            challenge.setConsumed(true);
            repository.save(challenge);
            throw new InvalidInputException("Too many verification attempts");
        }

        challenge.setAttempts(challenge.getAttempts() + 1);

        byte[] expected = HexFormat.of().parseHex(challenge.getCodeHash());
        byte[] actual = HexFormat.of().parseHex(hashCode(challengeId, rawCode == null ? "" : rawCode.trim()));

        if (!MessageDigest.isEqual(expected, actual)) {
            repository.save(challenge);
            throw new InvalidInputException("Invalid verification code");
        }

        challenge.setConsumed(true);
        repository.save(challenge);

        User user = challenge.getUser();
        if (!user.isActivated()) {
            throw new InvalidInputException("Account is deactivated");
        }
        return user;
    }

    @Transactional
    public MfaChallenge resend(String challengeId) {
        MfaChallenge challenge = repository.findByChallengeId(challengeId)
                .orElseThrow(() -> new InvalidInputException("Invalid verification challenge"));

        Instant now = Instant.now();
        if (challenge.isConsumed() || now.isAfter(challenge.getExpiresAt())) {
            throw new InvalidInputException("Verification challenge has expired");
        }
        if (challenge.getResendCount() >= MAX_RESENDS) {
            throw new InvalidInputException("Maximum resend limit reached");
        }
        if (challenge.getLastSentAt().plus(RESEND_COOLDOWN).isAfter(now)) {
            throw new InvalidInputException("Please wait before requesting another code");
        }

        String rawCode = generateSixDigitCode();
        challenge.setCodeHash(hashCode(challengeId, rawCode));
        challenge.setLastSentAt(now);
        challenge.setResendCount(challenge.getResendCount() + 1);
        challenge.setAttempts(0);

        repository.save(challenge);
        dispatch(challenge.getUser(), challenge.getChannel(), rawCode);
        return challenge;
    }

    public String maskDestination(User user, MfaChallenge.Channel channel) {
        if (channel == MfaChallenge.Channel.EMAIL && user.getEmail() != null) {
            String email = user.getEmail();
            int at = email.indexOf('@');
            return at > 1 ? email.charAt(0) + "***" + email.substring(at) : "***" + email.substring(at);
        }
        if (channel == MfaChallenge.Channel.SMS && user.getPhone() != null) {
            String digits = user.getPhone().replaceAll("\\D", "");
            String last4 = digits.length() >= 4 ? digits.substring(digits.length() - 4) : digits;
            return "***-***-" + last4;
        }
        return "";
    }

    private void validateDestination(User user, MfaChallenge.Channel channel) {
        if (channel == MfaChallenge.Channel.EMAIL && (user.getEmail() == null || user.getEmail().isBlank())) {
            throw new InvalidInputException("Email MFA is not configured for this account");
        }
        if (channel == MfaChallenge.Channel.SMS && (user.getPhone() == null || user.getPhone().isBlank())) {
            throw new InvalidInputException("SMS MFA is not configured for this account");
        }
    }

    private void dispatch(User user, MfaChallenge.Channel channel, String rawCode) {
        OtpSender sender = senders.stream()
                .filter(s -> s.supports(channel))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No OTP sender registered for " + channel));
        sender.sendOtp(user, channel, rawCode, TTL_MINUTES);
    }

    private String generateSixDigitCode() {
        int value = secureRandom.nextInt(1_000_000);
        return String.format("%06d", value);
    }

    private String hashCode(String challengeId, String rawCode) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(otpPepper, "HmacSHA256"));
            byte[] digest = mac.doFinal((challengeId + ":" + rawCode).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to hash OTP code", ex);
        }
    }
    @Value("${app.mfa.enabled:true}")
    private boolean mfaEnabled;

    /**
     * Whether this user must complete a verification code after the password step.
     * <p>
     * Currently everyone does when {@code app.mfa.enabled} is true (the default). Set it to
     * false in {@code application.properties} to skip 2FA while testing. The {@code user}
     * parameter is there so you can later make it depend on role.
     *
     * @param user the user who just passed the password check
     * @return true if a code must be sent and verified before issuing a token
     */
    public boolean isMfaRequired(User user) {
        this.user = user;
        return mfaEnabled;
    }

    /**
     * Picks where to send the code: email if the user has one, otherwise SMS if they have
     * a phone number.
     *
     * @param user the user who needs a code
     * @return {@code EMAIL} or {@code SMS}
     * @throws InvalidInputException if the user has neither an email nor a phone on file
     */
    public MfaChallenge.Channel resolveChannel(User user) {
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            return MfaChallenge.Channel.EMAIL;
        }
        if (user.getPhone() != null && !user.getPhone().isBlank()) {
            return MfaChallenge.Channel.SMS;
        }
        throw new InvalidInputException(
                "No email or phone on file for verification codes. Ask an admin to add one.");
    }
    @jakarta.annotation.PostConstruct
    void verifySenderConfigured() {
        if (mfaEnabled && senders.isEmpty()) {
            throw new IllegalStateException(
                    "MFA is enabled but no OtpSender is active. Use the 'dev' profile locally "
                            + "or configure a real sender.");
        }
    }

}