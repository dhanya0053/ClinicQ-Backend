package com.infy.scheduler;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.infy.entity.Token;
import com.infy.models.TokenStatus;
import com.infy.repository.TokenRepository;

import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;

@Service
public class TokenScheduler {

    @Autowired
    private TokenRepository tokenRepository;

    @PostConstruct
    public void runOnStartUp() {
        expireOldTokens();
    }

    @Transactional
    public void expireOldTokens() {

        LocalDate today = LocalDate.now();

        List<Token> oldTokens = tokenRepository.findByDateBefore(today);

        for (Token token : oldTokens) {
            token.setTokenNumber(null);
            token.setTokenDisplay(null);
            token.setPosition(null);
            token.setStatus(TokenStatus.EXPIRED);
        }

        tokenRepository.saveAll(oldTokens);

        System.out.println("Old tokens expired successfully");
    }
}