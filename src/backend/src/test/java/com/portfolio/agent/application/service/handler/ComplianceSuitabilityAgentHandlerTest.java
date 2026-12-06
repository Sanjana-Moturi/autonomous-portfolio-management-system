package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.compliance.application.service.InvariantVerifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComplianceSuitabilityAgentHandlerTest {

    @Mock InvariantVerifier verifier;

    private final UUID runId = UUID.randomUUID();
    private final AgentExecutionContext context =
            new AgentExecutionContext(runId, 0, LocalDate.of(2026, 1, 1), null, null);

    private static Map<String, Long> counts(long approval, long cash) {
        Map<String, Long> m = new LinkedHashMap<>();
        m.put("EXECUTED_WITHOUT_APPROVAL", approval);
        m.put("NEGATIVE_CASH", cash);
        return m;
    }

    @Test
    void returnsNumberOfInvariantsWhenAllHold() {
        when(verifier.check(runId)).thenReturn(counts(0, 0));
        var handler = new ComplianceSuitabilityAgentHandler(verifier);

        assertThat(handler.execute(context)).isEqualTo(2);
    }

    @Test
    void failsClosedWhenAnyInvariantIsViolated() {
        when(verifier.check(runId)).thenReturn(counts(0, 3));
        var handler = new ComplianceSuitabilityAgentHandler(verifier);

        assertThatThrownBy(() -> handler.execute(context))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NEGATIVE_CASH=3");
    }
}