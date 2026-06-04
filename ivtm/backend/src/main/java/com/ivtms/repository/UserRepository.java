package com.ivtms.repository;

import com.ivtms.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<User> {
    Optional<User> findByEmail(String email);
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByAadhaarNumber(String aadhaarNumber);
    Boolean existsByEmail(String email);
    Boolean existsByAadhaarNumber(String aadhaarNumber);
    long countByRole(String role);
    long countByStatus(String status);
    java.util.List<User> findAllByOrderByCreatedAtDesc();

    @org.springframework.data.jpa.repository.Query("SELECT DISTINCT u.role FROM User u")
    java.util.List<String> findDistinctRoles();

    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE LOWER(u.fullName) LIKE LOWER(CONCAT('%', :fullName, '%')) OR LOWER(u.email) LIKE LOWER(CONCAT('%', :username, '%'))")
    java.util.List<User> findByFullNameContainingIgnoreCaseOrUsernameContainingIgnoreCase(@org.springframework.data.repository.query.Param("fullName") String fullName, @org.springframework.data.repository.query.Param("username") String username);

    default java.util.Optional<User> findByUsername(String username) {
        return findByEmailIgnoreCase(username);
    }
}
