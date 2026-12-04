package com.portfolio.instrument.infrastructure.persistence;

import com.portfolio.instrument.application.InstrumentApplicationService;
import com.portfolio.instrument.application.command.CreateInstrumentCommand;
import com.portfolio.instrument.domain.exception.DuplicateInstrumentCodeException;
import com.portfolio.instrument.domain.model.CouponFrequency;
import com.portfolio.instrument.domain.model.CreditRating;
import com.portfolio.instrument.domain.model.DayCountConvention;
import com.portfolio.instrument.infrastructure.persistence.entity.FinancialInstrumentEntity;
import com.portfolio.instrument.infrastructure.persistence.repository.FinancialInstrumentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.enabled=true"
})
@Import(InstrumentApplicationService.class)
@Testcontainers
class InstrumentPersistenceIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.6-alpine")
                    .withDatabaseName("portfolio_test")
                    .withUsername("test_user")
                    .withPassword("test_password");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private FinancialInstrumentRepository instrumentRepository;

    @Autowired
    private InstrumentApplicationService instrumentApplicationService;

    @Test
    void shouldPersistAndRetrieveInstrumentWithExactDatabaseMappings() {
        FinancialInstrumentEntity instrument = createEntity("BOND-TEST-001");

        instrumentRepository.saveAndFlush(instrument);

        FinancialInstrumentEntity retrieved = instrumentRepository
                .findByInstrumentCode("BOND-TEST-001")
                .orElseThrow();

        assertThat(retrieved.getId()).isEqualTo(instrument.getId());
        assertThat(retrieved.getInstrumentCode()).isEqualTo("BOND-TEST-001");
        assertThat(retrieved.getIssuerCode()).isEqualTo("ISSUER-ALPHA");
        assertThat(retrieved.getIssuerName()).isEqualTo("Alpha Financial Ltd");
        assertThat(retrieved.getSector()).isEqualTo("FINANCIALS");
        assertThat(retrieved.getCreditRating()).isEqualTo("AAA");
        assertThat(retrieved.getCurrency()).isEqualTo("INR");
        assertThat(retrieved.getFaceValue()).isEqualByComparingTo("1000.2500");
        assertThat(retrieved.getCouponRate()).isEqualByComparingTo("0.07500000");
        assertThat(retrieved.getCouponFrequency()).isEqualTo((short) 2);
        assertThat(retrieved.getIssueDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(retrieved.getMaturityDate()).isEqualTo(LocalDate.of(2031, 1, 1));
        assertThat(retrieved.getDayCountConvention()).isEqualTo("30_360");
        assertThat(retrieved.isActive()).isTrue();
        assertThat(retrieved.getCreatedAt()).isNotNull();
        assertThat(retrieved.getUpdatedAt()).isNotNull();
    }

    @Test
    void shouldConvertPersistedInstrumentBackToDomainCorrectly() {
        FinancialInstrumentEntity entity = createEntity("BOND-TEST-002");

        instrumentRepository.saveAndFlush(entity);

        var domain = instrumentRepository
                .findByInstrumentCode("BOND-TEST-002")
                .orElseThrow()
                .toDomain();

        assertThat(domain.getInstrumentCode()).isEqualTo("BOND-TEST-002");
        assertThat(domain.getCreditRating()).isEqualTo(CreditRating.AAA);
        assertThat(domain.getCouponFrequency()).isEqualTo(CouponFrequency.SEMIANNUAL);
        assertThat(domain.getDayCountConvention()).isEqualTo(DayCountConvention.THIRTY_360);
        assertThat(domain.getFaceValue()).isEqualByComparingTo("1000.2500");
        assertThat(domain.getCouponRate()).isEqualByComparingTo("0.07500000");
        assertThat(domain.isActive()).isTrue();
    }

    @Test
    void shouldPersistInactiveInstrumentAndPreserveInactiveDomainState() {
        FinancialInstrumentEntity entity = createEntity("BOND-TEST-003");

        var inactiveDomain = entity.toDomain();
        inactiveDomain.deactivate();

        FinancialInstrumentEntity inactiveEntity =
                FinancialInstrumentEntity.fromDomain(inactiveDomain);

        instrumentRepository.saveAndFlush(inactiveEntity);

        FinancialInstrumentEntity retrieved = instrumentRepository
                .findByInstrumentCode("BOND-TEST-003")
                .orElseThrow();

        assertThat(retrieved.isActive()).isFalse();
        assertThat(retrieved.toDomain().isActive()).isFalse();
        assertThat(instrumentRepository.findAllByActiveTrue())
                .extracting(FinancialInstrumentEntity::getInstrumentCode)
                .doesNotContain("BOND-TEST-003");
    }

    @Test
    void shouldFindActiveInstrumentsByIssuerSectorAndRating() {
        instrumentRepository.saveAndFlush(createEntity("BOND-TEST-004"));

        assertThat(instrumentRepository.findAllByIssuerCodeAndActiveTrue("ISSUER-ALPHA"))
                .extracting(FinancialInstrumentEntity::getInstrumentCode)
                .contains("BOND-TEST-004");

        assertThat(instrumentRepository.findAllBySectorAndActiveTrue("FINANCIALS"))
                .extracting(FinancialInstrumentEntity::getInstrumentCode)
                .contains("BOND-TEST-004");

        assertThat(instrumentRepository.findAllByCreditRatingAndActiveTrue("AAA"))
                .extracting(FinancialInstrumentEntity::getInstrumentCode)
                .contains("BOND-TEST-004");
    }

    @Test
    void shouldCreateAndRetrieveInstrumentThroughApplicationService() {
        CreateInstrumentCommand command = createCommand("BOND-SERVICE-001");

        var created = instrumentApplicationService.createInstrument(command);

        assertThat(created.id()).isNotNull();
        assertThat(created.instrumentCode()).isEqualTo("BOND-SERVICE-001");
        assertThat(created.creditRating()).isEqualTo(CreditRating.AAA);
        assertThat(created.couponFrequency()).isEqualTo(CouponFrequency.SEMIANNUAL);
        assertThat(created.dayCountConvention()).isEqualTo(DayCountConvention.THIRTY_360);
        assertThat(created.faceValue()).isEqualByComparingTo("1000.2500");
        assertThat(created.couponRate()).isEqualByComparingTo("0.07500000");
        assertThat(created.active()).isTrue();
        assertThat(created.createdAt()).isNotNull();
        assertThat(created.updatedAt()).isNotNull();

        var retrieved = instrumentApplicationService
                .getInstrumentByCode("BOND-SERVICE-001");

        assertThat(retrieved.id()).isEqualTo(created.id());
        assertThat(retrieved.instrumentCode()).isEqualTo("BOND-SERVICE-001");
        assertThat(instrumentRepository.existsByInstrumentCode("BOND-SERVICE-001"))
                .isTrue();
    }

    @Test
    void shouldRejectDuplicateInstrumentCodeThroughApplicationService() {
        CreateInstrumentCommand command = createCommand("BOND-SERVICE-002");

        instrumentApplicationService.createInstrument(command);

        assertThatThrownBy(() ->
                instrumentApplicationService.createInstrument(command))
                .isInstanceOf(DuplicateInstrumentCodeException.class)
                .hasMessageContaining("BOND-SERVICE-002");
    }

    @Test
    void shouldRejectUnknownInstrumentCodeThroughApplicationService() {
        assertThatThrownBy(() ->
                instrumentApplicationService.getInstrumentByCode("UNKNOWN-BOND"))
                .hasMessageContaining("UNKNOWN-BOND");
    }

    private FinancialInstrumentEntity createEntity(String code) {
        return FinancialInstrumentEntity.fromDomain(
                new com.portfolio.instrument.domain.model.FinancialInstrument(
                        UUID.randomUUID(),
                        code,
                        "ISSUER-ALPHA",
                        "Alpha Financial Ltd",
                        "FINANCIALS",
                        CreditRating.AAA,
                        "INR",
                        new BigDecimal("1000.2500"),
                        new BigDecimal("0.07500000"),
                        CouponFrequency.SEMIANNUAL,
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2031, 1, 1),
                        DayCountConvention.THIRTY_360
                )
        );
    }

    private CreateInstrumentCommand createCommand(String code) {
        return new CreateInstrumentCommand(
                code,
                "ISSUER-ALPHA",
                "Alpha Financial Ltd",
                "FINANCIALS",
                CreditRating.AAA,
                "INR",
                new BigDecimal("1000.2500"),
                new BigDecimal("0.07500000"),
                CouponFrequency.SEMIANNUAL,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2031, 1, 1),
                DayCountConvention.THIRTY_360
        );
    }
}