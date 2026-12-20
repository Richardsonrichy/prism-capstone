
import com.prism.gateway.infrastructure.persistence.repository.UsageRepository;
import com.prism.gateway.GatewayApplication;
import java.util.List;


import com.prism.gateway.domain.entity.Usage;
import com.prism.gateway.domain.entity.VirtualKey;
import com.prism.gateway.infrastructure.persistence.repository.VirtualKeyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;


import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ContextConfiguration(classes = GatewayApplication.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class UsageRepositoryTest {

    @Autowired
    private UsageRepository usageRepository;

    @Autowired
    private VirtualKeyRepository virtualKeyRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void calculateTotalSpend_shouldSumUsageForKeyAndTimeRange() {
        VirtualKey key = new VirtualKey();
        key.setKeyHash("test-hash-" + java.util.UUID.randomUUID());
        key.setName("Usage test key");
        key.setAllowedModels(List.of("fast", "smart", "auto"));
        key.setMonthlyBudgetUsd(new BigDecimal("50.00"));
        key.setRpmLimit(10);
        key.setTpmLimit(1000L);
        key.setCacheEnabled(false);
        key.setActive(true);
        key.setCreatedAt(Instant.now());
        key.setUpdatedAt(Instant.now());

        VirtualKey savedKey = virtualKeyRepository.saveAndFlush(key);

        Instant start = Instant.parse("2026-10-01T00:00:00Z");
        Instant end = Instant.parse("2026-11-01T00:00:00Z");

        saveUsage(savedKey.getId(), "req-1", "0.020000",
                Instant.parse("2026-10-02T00:00:00Z"));
        saveUsage(savedKey.getId(), "req-2", "0.030000",
                Instant.parse("2026-10-10T00:00:00Z"));
        saveUsage(savedKey.getId(), "req-3", "0.050000",
                Instant.parse("2026-11-01T00:00:00Z"));

        BigDecimal total = usageRepository.calculateTotalSpend(
                savedKey.getId(), start, end);

        assertThat(total).isEqualByComparingTo("0.050000");
    }

    private void saveUsage(
            Long keyId, String requestId, String cost, Instant createdAt) {

        Usage usage = new Usage();
        usage.setVirtualKeyId(keyId);
        usage.setRequestId(requestId);
        usage.setCostUsd(new BigDecimal(cost));

        jdbcTemplate.update(
                """
                INSERT INTO usage_records
                    (virtual_key_id, request_id, model, input_tokens,
                     output_tokens, cost_usd, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                keyId, requestId, "test-model", 10L, 5L,
                new BigDecimal(cost),
                java.sql.Timestamp.from(createdAt)
        );
    }
}

