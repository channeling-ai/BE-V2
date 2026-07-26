package channeling.be.global.infrastructure.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * BID(빌키) 양방향 암호화. AES-256-GCM(인증 암호화).
 *
 * JPA AttributeConverter 는 Hibernate 가 직접 생성해서 DI 가 안 되므로,
 * 이 Spring 빈이 시작 시 static KEY 를 세팅하고 Converter 는 static 메서드를 호출한다.
 * (프로젝트의 SpringContextHolder 와 동일한 static-holder 패턴)
 */
@Component
public class BidCipher {

    private static final int IV_LEN = 12;      // GCM 권장 IV 12바이트
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private static SecretKeySpec KEY;

    public BidCipher(@Value("${BID_ENCRYPT_KEY}") String key) {
        try {
            // env 값 길이에 상관없이 SHA-256 으로 32바이트(AES-256) 키 도출
            byte[] keyBytes = MessageDigest.getInstance("SHA-256")
                    .digest(key.getBytes(StandardCharsets.UTF_8));
            KEY = new SecretKeySpec(keyBytes, "AES");
        } catch (Exception e) {
            throw new IllegalStateException("BID 암호화 키 초기화 실패", e);
        }
    }

    /** 평문 → base64(iv || ciphertext+tag) */
    public static String encrypt(String plain) {
        try {
            byte[] iv = new byte[IV_LEN];
            RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, KEY, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));

            byte[] out = ByteBuffer.allocate(iv.length + ct.length).put(iv).put(ct).array();
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("BID 암호화 실패", e);
        }
    }

    /** base64(iv || ciphertext+tag) → 평문 */
    public static String decrypt(String enc) {
        try {
            byte[] all = Base64.getDecoder().decode(enc);
            byte[] iv = Arrays.copyOfRange(all, 0, IV_LEN);
            byte[] ct = Arrays.copyOfRange(all, IV_LEN, all.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, KEY, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("BID 복호화 실패", e);
        }
    }
}
