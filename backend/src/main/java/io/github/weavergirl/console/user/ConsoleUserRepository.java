package io.github.weavergirl.console.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for signed-in members. */
public interface ConsoleUserRepository extends JpaRepository<ConsoleUser, Long> {

  Optional<ConsoleUser> findByGithubId(String githubId);
}
