package channeling.be.global.infrastructure.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * BID 를 DB 에 저장할 땐 암호화, 읽을 땐 복호화한다.
 * 엔티티 필드에 @Convert(converter = BidEncryptConverter.class) 로 적용.
 * → 코드에선 평문 BID, DB엔 암호문.
 */
@Converter
public class BidEncryptConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String plain) {
        return plain == null ? null : BidCipher.encrypt(plain);
    }

    @Override
    public String convertToEntityAttribute(String encrypted) {
        return encrypted == null ? null : BidCipher.decrypt(encrypted);
    }
}
