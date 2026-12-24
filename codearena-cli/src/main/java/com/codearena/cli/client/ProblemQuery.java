package com.codearena.cli.client;

import com.codearena.contracts.problem.Difficulty;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record ProblemQuery(
        Optional<String> topic,
        Optional<Difficulty> difficulty,
        Optional<String> search,
        int page,
        int size) {

    public String toQueryString() {
        List<String> params = new ArrayList<>();
        topic.filter(s -> !s.isBlank()).ifPresent(v -> params.add("topic=" + encode(v)));
        difficulty.ifPresent(v -> params.add("difficulty=" + encode(v.name())));
        search.filter(s -> !s.isBlank()).ifPresent(v -> params.add("q=" + encode(v)));
        params.add("page=" + Math.max(0, page));
        params.add("size=" + Math.max(1, size));
        return "?" + String.join("&", params);
    }

    private String encode(String value) {
        return URLEncoder.encode(value.trim(), StandardCharsets.UTF_8);
    }
}
