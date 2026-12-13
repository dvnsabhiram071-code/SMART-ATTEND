package com.kishkinda.smartattend.security;

import com.kishkinda.smartattend.entity.User;
import com.kishkinda.smartattend.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {
    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        String clean = identifier == null ? "" : identifier.trim();
        User user = userRepository.findByUserCodeIgnoreCase(clean)
                .or(() -> userRepository.findByEmailIgnoreCase(clean))
                .or(() -> userRepository.findByMobileNumber(clean))
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + clean));
        return new UserPrincipal(user);
    }

    public UserDetails loadUserById(Long id, boolean passwordChangeOnly) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with id: " + id));
        return new UserPrincipal(user, passwordChangeOnly);
    }
}
