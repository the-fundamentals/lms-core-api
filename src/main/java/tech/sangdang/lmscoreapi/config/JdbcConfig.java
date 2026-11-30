package tech.sangdang.lmscoreapi.config;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jdbc.repository.config.AbstractJdbcConfiguration;
import org.springframework.data.jdbc.repository.config.EnableJdbcAuditing;
import org.springframework.data.jdbc.repository.config.EnableJdbcRepositories;
import tech.sangdang.lmscoreapi.common.persistence.BaseJdbcRepositoryImpl;
import tech.sangdang.lmscoreapi.common.persistence.CreatorDetailsConverters;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableJdbcAuditing(dateTimeProviderRef = "utcOffsetDateTimeProvider")
@EnableJdbcRepositories(
    basePackages = "tech.sangdang.lmscoreapi",
    repositoryBaseClass = BaseJdbcRepositoryImpl.class)
@RequiredArgsConstructor
public class JdbcConfig extends AbstractJdbcConfiguration {

  private final JsonMapper jsonMapper;

  /** Auditing must emit OffsetDateTime — Spring's default provider returns LocalDateTime. */
  @Bean
  DateTimeProvider utcOffsetDateTimeProvider() {
    return () -> Optional.of(OffsetDateTime.now(ZoneOffset.UTC));
  }

  @Override
  protected List<?> userConverters() {
    return List.of(
        new CreatorDetailsConverters.ToJsonb(jsonMapper),
        new CreatorDetailsConverters.FromString(jsonMapper),
        new CreatorDetailsConverters.FromPGobject(jsonMapper));
  }
}
