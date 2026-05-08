package com.tecnocomfenalco.edurag.eduraggroq.service;

import com.tecnocomfenalco.edurag.eduraggroq.dto.RagResponseDto;
import com.tecnocomfenalco.edurag.eduraggroq.model.DocumentChunk;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class RagService {

    private final RetrievalService retrievalService;
    private final GroqService groqService;

    public RagService(RetrievalService retrievalService, GroqService groqService) {

        this.retrievalService = retrievalService;
        this.groqService = groqService;
    }

    public RagResponseDto ask(String question) {

        List<DocumentChunk> chunks = retrievalService.retrieve(question, 2);

        // VALIDACIÓN SI NO ENCUENTRA INFORMACIÓN RELEVANTE

        if (chunks == null
                || chunks.isEmpty()
                || chunks.get(0).getScore() < 0.15) {

            return new RagResponseDto(
                    "No se encontró información relacionada en la base documental de ACME.",
                    new ArrayList<>(),
                    new ArrayList<>(),
                    false
            );
        }

        String context = buildContext(chunks);

        String answer;

        try {

            answer = groqService.generateAnswer(question, context);

            // VALIDACIÓN EXTRA SI LA IA RESPONDE FUERA DE CONTEXTO

            if (answer == null
                    || answer.trim().isEmpty()
                    || answer.toLowerCase().contains("no tengo información")
                    || answer.toLowerCase().contains("desconozco")
                    || answer.toLowerCase().contains("no dispongo")) {

                answer = "No se encontró información relacionada en la base documental de ACME.";
            }

        } catch (Exception e) {

            answer = "No fue posible consultar Groq. Contexto recuperado localmente:\n\n" + context;
        }

        List<String> sources = chunks.stream()
                .map(DocumentChunk::getSource)
                .distinct()
                .collect(Collectors.toList());

        List<String> retrievedChunks = chunks.stream()
                .map(chunk -> String.format(
                        "[%s | score %.3f]\n%s",
                        chunk.getSource(),
                        chunk.getScore(),
                        chunk.getContent()
                ))
                .collect(Collectors.toList());

        return new RagResponseDto(
                answer,
                sources,
                retrievedChunks,
                true
        );
    }

    private String buildContext(List<DocumentChunk> chunks) {

        StringBuilder sb = new StringBuilder();

        for (DocumentChunk chunk : chunks) {

            sb.append("Fuente: ")
                    .append(chunk.getSource())
                    .append("\n");

            sb.append("Fragmento: ")
                    .append(chunk.getContent())
                    .append("\n\n");
        }

        return sb.toString();
    }
}