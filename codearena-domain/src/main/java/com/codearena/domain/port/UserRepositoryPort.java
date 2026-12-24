package com.codearena.domain.port;

import com.codearena.domain.common.PageRequest;
import com.codearena.domain.common.PageSlice;
import com.codearena.domain.identity.User;
import com.codearena.domain.identity.UserFilter;
import java.util.Optional;

public interface UserRepositoryPort {

    User save(User user);

    Optional<User> findById(long id);

    Optional<User> findByUsernameIgnoreCase(String username);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    PageSlice<User> findAll(UserFilter filter, PageRequest pageRequest);
}
