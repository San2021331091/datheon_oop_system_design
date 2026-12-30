package com.finora.repository;

import com.finora.domain.AppUser;
import com.finora.domain.UserRole;
import org.springframework.data.repository.Repository;
import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends Repository<AppUser, Long> {
    AppUser save(AppUser user);
    void delete(AppUser user);
    Optional<AppUser> findByUsernameLower(String usernameLower);
    List<AppUser> findAllByOrderByCreatedAtAscUsernameAsc();
    boolean existsByRole(UserRole role);
    boolean existsByUsernameLower(String usernameLower);
    long countByRoleAndEnabled(UserRole role, boolean enabled);
    long count();
}
