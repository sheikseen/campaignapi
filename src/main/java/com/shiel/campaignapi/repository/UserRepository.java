package com.shiel.campaignapi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import com.shiel.campaignapi.entity.User;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Integer>, JpaSpecificationExecutor<User> {

	Optional<User> findByEmail(String email);

	boolean existsByPhone(String phone);
	boolean existsByEmail(String email);

	Optional<User> findByPhone(String phone);

	boolean existsByRoles_RoleName(String roleName);
}
