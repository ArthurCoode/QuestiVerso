package com.questiverso.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, UUID> {

	@Query("SELECT u FROM User u WHERE lower(u.email) = lower(:email)")
	Optional<User> findByEmail(String email);

	@Query("SELECT u FROM User u WHERE lower(u.username) = lower(:username)")
	Optional<User> findByUsername(String username);

}
