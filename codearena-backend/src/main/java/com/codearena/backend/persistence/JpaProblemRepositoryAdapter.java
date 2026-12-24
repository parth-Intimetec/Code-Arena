package com.codearena.backend.persistence;

import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.port.ProblemRepositoryPort;
import com.codearena.domain.problem.Problem;
import com.codearena.domain.problem.ProblemFilter;
import com.codearena.domain.problem.Topic;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class JpaProblemRepositoryAdapter implements ProblemRepositoryPort {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {};

    private final ProblemJpaRepository problemRepository;
    private final TopicJpaRepository topicRepository;
    private final JsonMapper jsonMapper;

    public JpaProblemRepositoryAdapter(
            ProblemJpaRepository problemRepository,
            TopicJpaRepository topicRepository,
            JsonMapper jsonMapper) {
        this.problemRepository = problemRepository;
        this.topicRepository = topicRepository;
        this.jsonMapper = jsonMapper;
    }

    @Override
    @Transactional
    public Problem save(Problem problem) {
        List<Long> topicIds = problem.topics().stream().map(Topic::id).toList();
        Set<TopicJpaEntity> topicEntities =
                new LinkedHashSet<>(topicRepository.findAllById(topicIds));
        String constraintsJson = writeConstraints(problem.constraints());
        ProblemJpaEntity saved =
                problemRepository.save(
                        ProblemJpaEntity.fromDomain(problem, constraintsJson, topicEntities));
        return toDomain(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Problem> findById(long id) {
        return problemRepository.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Problem> findBySlugIgnoreCase(String slug) {
        return problemRepository.findBySlugIgnoreCase(slug).map(this::toDomain);
    }

    @Override
    public boolean existsBySlugIgnoreCase(String slug) {
        return problemRepository.existsBySlugIgnoreCase(slug);
    }

    @Override
    @Transactional(readOnly = true)
    public PageSlice<Problem> findAll(ProblemFilter filter, PageRequest pageRequest) {
        org.springframework.data.domain.PageRequest springPage =
                org.springframework.data.domain.PageRequest.of(
                        pageRequest.page(), pageRequest.size(), Sort.by(Sort.Direction.ASC, "id"));
        Page<ProblemJpaEntity> page =
                problemRepository.findAll(toSpecification(filter), springPage);
        List<Problem> items = page.getContent().stream().map(this::toDomain).toList();
        return new PageSlice<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findMatchingIds(ProblemFilter filter) {
        return problemRepository.findAll(toSpecification(filter)).stream()
                .map(ProblemJpaEntity::getId)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long count() {
        return problemRepository.count();
    }

    private Specification<ProblemJpaEntity> toSpecification(ProblemFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!filter.includeInactive()) {
                predicates.add(cb.isTrue(root.get("active")));
            }
            filter.difficulty()
                    .ifPresent(diff -> predicates.add(cb.equal(root.get("difficulty"), diff)));
            filter.topicCode()
                    .ifPresent(code -> predicates.add(topicPredicate(root, query, cb, code)));
            filter.searchQuery()
                    .filter(q -> !q.isBlank())
                    .ifPresent(q -> predicates.add(searchPredicate(root, cb, q)));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private Predicate topicPredicate(
            Root<ProblemJpaEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb, String code) {
        query.distinct(true);
        Join<Object, Object> topicJoin = root.join("topics");
        return cb.equal(cb.lower(topicJoin.get("code")), code.toLowerCase(Locale.ROOT));
    }

    private Predicate searchPredicate(
            Root<ProblemJpaEntity> root, CriteriaBuilder cb, String queryText) {
        String pattern = "%" + queryText.trim().toLowerCase(Locale.ROOT) + "%";
        return cb.or(
                cb.like(cb.lower(root.get("title")), pattern),
                cb.like(cb.lower(root.get("slug")), pattern));
    }

    private Problem toDomain(ProblemJpaEntity entity) {
        List<String> constraints =
                jsonMapper.readValue(entity.getConstraintsJson(), STRING_LIST_TYPE);
        return entity.toDomain(constraints);
    }

    private String writeConstraints(List<String> constraints) {
        return jsonMapper.writeValueAsString(constraints);
    }
}
