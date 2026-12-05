package com.portfolio.agent.application.service.handler;

import com.portfolio.agent.application.service.AgentExecutionContext;
import com.portfolio.agent.application.service.AgentHandler;
import com.portfolio.agent.domain.model.AgentType;
import com.portfolio.client.infrastructure.persistence.repository.ClientInvestmentProfileRepository;
import com.portfolio.client.infrastructure.persistence.repository.ClientRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Component
public class ClientProfilingAgentHandler implements AgentHandler {

    private final ClientRepository clientRepository;
    private final ClientInvestmentProfileRepository profileRepository;

    public ClientProfilingAgentHandler(
            ClientRepository clientRepository,
            ClientInvestmentProfileRepository profileRepository) {
        this.clientRepository = Objects.requireNonNull(clientRepository);
        this.profileRepository = Objects.requireNonNull(profileRepository);
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.CLIENT_PROFILING;
    }

    @Override
    @Transactional(readOnly = true)
    public int execute(AgentExecutionContext context) {
        Objects.requireNonNull(context, "Agent context is required");

        var clients = clientRepository.findAll();

        for (var client : clients) {
            if (!profileRepository.existsById(client.getId())) {
                throw new IllegalStateException(
                        "Investment profile is missing for client: " + client.getId());
            }
        }

        return clients.size();
    }
}