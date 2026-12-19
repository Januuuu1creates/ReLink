package com.relink.repository;

import com.relink.model.User;
import com.relink.model.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void savesUserAndFindsByEmail() {
        User user = new User(
                "Meera Nair",
                "meera@volunteer.org",
                "$2a$10$hashedpasswordplaceholdervalue",
                "9988776655",
                UserRole.VOLUNTEER
        );

        User saved = userRepository.saveAndFlush(user);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(userRepository.existsByEmail("meera@volunteer.org")).isTrue();
        assertThat(userRepository.findByEmail("meera@volunteer.org"))
                .isPresent()
                .get()
                .extracting(User::getRole)
                .isEqualTo(UserRole.VOLUNTEER);
    }
}
