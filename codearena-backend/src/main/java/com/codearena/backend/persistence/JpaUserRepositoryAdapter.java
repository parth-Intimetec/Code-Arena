package com.codearena.backend.persistence;

import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.identity.User;
import com.codearena.domain.identity.UserFilter;
import com.codearena.domain.port.UserRepositoryPort;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
public class JpaUserRepositoryAdapter implements UserRepositoryPort {

    private final UserJpaRepository repository;

    public JpaUserRepositoryAdapter(UserJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public User save(User user) {
        return repository.save(UserJpaEntity.fromDomain(user)).toDomain();
    }

    @Override
    public Optional<User> findById(long id) {
        return repository.findById(id).map(UserJpaEntity::toDomain);
    }

    @Override
    public Optional<User> findByUsernameIgnoreCase(String username) {
        return repository.findByUsernameIgnoreCase(username).map(UserJpaEntity::toDomain);
    }

    @Override
    public Optional<User> findByEmailIgnoreCase(String email) {
        return repository.findByEmailIgnoreCase(email).map(UserJpaEntity::toDomain);
    }

    @Override
    public boolean existsByUsernameIgnoreCase(String username) {
        return repository.existsByUsernameIgnoreCase(username);
    }

    @Override
    public boolean existsByEmailIgnoreCase(String email) {
        return repository.existsByEmailIgnoreCase(email);
    }

    @Override
    public PageSlice<User> findAll(UserFilter filter, PageRequest pageRequest) {
        org.springframework.data.domain.PageRequest springPage =
                org.springframework.data.domain.PageRequest.of(
                        pageRequest.page(), pageRequest.size(), Sort.by(Sort.Direction.ASC, "id"));
        Page<UserJpaEntity> page = repository.findAll(toSpecification(filter), springPage);
        List<User> items = page.getContent().stream().map(UserJpaEntity::toDomain).toList();
        return new PageSlice<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }

    private Specification<UserJpaEntity> toSpecification(UserFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            filter.role().ifPresent(role -> predicates.add(cb.equal(root.get("role"), role)));
            filter.searchQuery()
                    .map(String::trim)
                    .filter(q -> !q.isEmpty())
                    .ifPresent(q -> {
                        String pattern = "%" + q.toLowerCase(Locale.ROOT) + "%";
                        predicates.add(
                                cb.or(
                                        cb.like(cb.lower(root.get("username")), pattern),
                                        cb.like(cb.lower(root.get("email")), pattern)));
                    });
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
