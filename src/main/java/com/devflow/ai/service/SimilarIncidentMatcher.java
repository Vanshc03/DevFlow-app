package com.devflow.ai.service;

import com.devflow.ai.dto.SimilarIncidentResponse;
import com.devflow.incident.model.Incident;
import com.devflow.incident.model.IncidentStatus;
import com.devflow.incident.repository.IncidentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class SimilarIncidentMatcher {

    private final IncidentRepository incidentRepository;
    private static final Pattern WORD_SPLIT = Pattern.compile("[\\s,.:;()\\[\\]{}'\"_\\-/]+");
    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "in", "on", "at", "for", "to", "of", "and", "or", "is",
            "are", "was", "were", "with", "by", "from", "it", "this", "that", "be", "as"
    );

    public List<SimilarIncidentResponse> findSimilarIncidents(Incident target, int limit) {
        log.debug("Searching for similar historical incidents for incident ID: {}", target.getId());

        List<Incident> candidates = incidentRepository.findAll().stream()
                .filter(i -> !i.getId().equals(target.getId()))
                .filter(i -> i.getStatus() == IncidentStatus.RESOLVED || i.getStatus() == IncidentStatus.CLOSED
                        || (i.getResolutionNotes() != null && !i.getResolutionNotes().isBlank()))
                .toList();

        if (candidates.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> targetTokens = extractSignificantTokens(
                target.getTitle(),
                target.getDescription(),
                target.getErrorMessage(),
                target.getServiceName()
        );

        List<ScoredIncident> scored = new ArrayList<>();

        for (Incident candidate : candidates) {
            List<String> matchingFactors = new ArrayList<>();
            double score = computeSimilarity(target, candidate, targetTokens, matchingFactors);

            if (score > 0.15) { // Minimum relevance threshold
                scored.add(new ScoredIncident(candidate, score, matchingFactors));
            }
        }

        return scored.stream()
                .sorted(Comparator.comparingDouble(ScoredIncident::score).reversed())
                .limit(limit)
                .map(s -> new SimilarIncidentResponse(
                        s.incident().getId(),
                        s.incident().getTitle(),
                        s.incident().getServiceName(),
                        s.incident().getSeverity(),
                        s.incident().getStatus(),
                        s.incident().getResolutionNotes(),
                        s.incident().getResolvedAt(),
                        Math.round(s.score() * 100.0) / 100.0,
                        s.matchingFactors()
                ))
                .toList();
    }

    private double computeSimilarity(
            Incident target,
            Incident candidate,
            Set<String> targetTokens,
            List<String> matchingFactors
    ) {
        double score = 0.0;

        // 1. Service Name Match (Weight: 0.35)
        if (target.getServiceName() != null && candidate.getServiceName() != null &&
                target.getServiceName().equalsIgnoreCase(candidate.getServiceName())) {
            score += 0.35;
            matchingFactors.add("Identical service affected: '" + candidate.getServiceName() + "'");
        }

        // 2. Token overlap on Title, Description, Error Message (Weight: 0.45)
        Set<String> candidateTokens = extractSignificantTokens(
                candidate.getTitle(),
                candidate.getDescription(),
                candidate.getErrorMessage(),
                candidate.getServiceName()
        );

        Set<String> intersection = new HashSet<>(targetTokens);
        intersection.retainAll(candidateTokens);

        if (!targetTokens.isEmpty() && !candidateTokens.isEmpty()) {
            Set<String> union = new HashSet<>(targetTokens);
            union.addAll(candidateTokens);
            double jaccard = (double) intersection.size() / (double) union.size();
            double tokenContribution = Math.min(0.45, jaccard * 1.5);
            score += tokenContribution;

            if (!intersection.isEmpty()) {
                List<String> topShared = intersection.stream()
                        .filter(t -> t.length() > 3)
                        .limit(4)
                        .toList();
                if (!topShared.isEmpty()) {
                    matchingFactors.add("Shared symptom/error keywords: " + topShared);
                }
            }
        }

        // 3. Exact Error Signature Match (Weight: 0.15)
        if (target.getErrorMessage() != null && candidate.getErrorMessage() != null) {
            String targetFirstLine = target.getErrorMessage().lines().findFirst().orElse("").trim();
            String candidateFirstLine = candidate.getErrorMessage().lines().findFirst().orElse("").trim();
            if (!targetFirstLine.isBlank() && targetFirstLine.equalsIgnoreCase(candidateFirstLine)) {
                score += 0.15;
                matchingFactors.add("Identical top-level exception stack signature");
            }
        }

        // 4. Resolution Quality Bonus (Weight: 0.05)
        if (candidate.getResolutionNotes() != null && candidate.getResolutionNotes().length() > 20) {
            score += 0.05;
            matchingFactors.add("Contains verified resolution steps and post-mortem notes");
        }

        return Math.min(1.0, score);
    }

    private Set<String> extractSignificantTokens(String... inputs) {
        Set<String> tokens = new HashSet<>();
        for (String input : inputs) {
            if (input == null || input.isBlank()) continue;
            String[] words = WORD_SPLIT.split(input.toLowerCase());
            for (String w : words) {
                if (w.length() >= 3 && !STOP_WORDS.contains(w)) {
                    tokens.add(w);
                }
            }
        }
        return tokens;
    }

    private record ScoredIncident(
            Incident incident,
            double score,
            List<String> matchingFactors
    ) {}
}
