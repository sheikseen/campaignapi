package com.shiel.campaignapi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.shiel.campaignapi.entity.User;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Integer>, JpaSpecificationExecutor<User> {

	Optional<User> findByEmail(String email);

	boolean existsByPhone(String phone);
	boolean existsByEmail(String email);

	Optional<User> findByPhone(String phone);

	boolean existsByRoles_RoleName(String roleName);

	/** Open accounts by the last 10 digits of the phone, because some are saved with a country code. */
	@Query("select u from User u where right(u.phone, 10) in :ends and (u.status is null or u.status <> com.shiel.campaignapi.entity.User$UserStatus.DEACTIVATED)")
	List<User> findOpenByPhoneEnds(Collection<String> ends);

	/** Admins and managers, who read prayer requests and questions. */
	@Query("select distinct u.userId from User u join u.roles r where r.roleName in ('ROLE_ADMIN', 'ROLE_MANAGER') and u.status = com.shiel.campaignapi.entity.User$UserStatus.ACTIVE")
	List<Integer> findManagerIds();
}
