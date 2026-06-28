package channeling.be.global.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

import java.net.URI;

@Configuration
public class S3Config {

    @Value("${cloud.aws.region.static}")
    private String region;

    @Value("${cloud.aws.credentials.access-key}")
    private String accessKey;

    @Value("${cloud.aws.credentials.secret-key}")
    private String secretKey;

    /**
     * S3-호환 endpoint URL.
     * - 비어있으면 AWS S3 default (s3.<region>.amazonaws.com) 사용
     * - 값이 있으면 그 endpoint로 override (예: OCI Object Storage S3-호환 API)
     * - prod/dev 환경별로 다른 값 주입 가능
     */
    @Value("${cloud.aws.endpoint-url:}")
    private String endpointUrl;

    @Bean
    public S3Client s3Client() {
        AwsBasicCredentials awsCreds = AwsBasicCredentials.create(accessKey, secretKey);

        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(awsCreds));

        // S3-호환 endpoint override (OCI 등). 빈 문자열이면 default AWS S3로
        if (endpointUrl != null && !endpointUrl.isBlank()) {
            builder.endpointOverride(URI.create(endpointUrl))
                    .forcePathStyle(true);   // OCI는 path-style 필수
        }

        return builder.build();
    }
}

