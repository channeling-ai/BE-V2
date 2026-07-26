package channeling.be.global.infrastructure.nicepay;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * NicePay 신버전(V2 REST) 빌키발급용 암호화 유틸.
 *
 * 신버전은 빌키발급이 key-in(카드정보를 서버가 받아 암호화) 방식만 지원한다.
 *  - encData: 카드정보를 querystring 으로 이어붙여 AES256-CBC 로 암호화, hex 인코딩 (encMode "A2")
 *  - key = SecretKey 앞 32byte, IV = SecretKey 앞 16byte
 *
 * ⚠️ 이 유틸은 카드번호(PAN)를 다룬다 — 테스트(샌드박스) 전용으로만 사용.
 *    실 운영 시 PCI-DSS 범위/계약 확인 필요.
 */
public class NicepayCryptoUtil {

    private NicepayCryptoUtil() {
    }

    /** 카드정보 → encData (AES256-CBC, hex). encMode="A2" 로 전송해야 함. */
    public static String encData(
            String cardNo, String expYear, String expMonth, String idNo, String cardPw,
            String secretKey) {

        String plain = "cardNo=" + cardNo
                + "&expYear=" + expYear
                + "&expMonth=" + expMonth
                + "&idNo=" + idNo
                + "&cardPw=" + cardPw;

        try {
            byte[] key = secretKey.substring(0, 32).getBytes(StandardCharsets.UTF_8);
            byte[] iv = secretKey.substring(0, 16).getBytes(StandardCharsets.UTF_8);

            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.ENCRYPT_MODE,
                    new SecretKeySpec(key, "AES"),
                    new IvParameterSpec(iv));

            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return toHex(encrypted);
        } catch (Exception e) {
            throw new IllegalStateException("encData 암호화 실패", e);
        }
    }

    /** Basic 인증 헤더 값: base64(clientKey:secretKey) */
    public static String basicAuth(String clientKey, String secretKey) {
        String raw = clientKey + ":" + secretKey;
        return Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
