package kz.cleaning.ais.auth;

import kz.cleaning.ais.user.User;
import kz.cleaning.ais.user.UserRepository;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public DatabaseUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByLogin(username)
                .orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));
        return new AppUserDetails(user);
    }

    public static class AppUserDetails implements UserDetails {
        private final Long id;
        private final String login;
        private final String passwordHash;
        private final String fullName;
        private final String role;
        private final boolean active;
        private final List<GrantedAuthority> authorities;

        public AppUserDetails(User user) {
            this.id = user.getId();
            this.login = user.getLogin();
            this.passwordHash = user.getPasswordHash();
            this.fullName = user.getFullName();
            this.role = user.getRole().name();
            this.active = user.isActive();
            this.authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        }

        public Long getId() {
            return id;
        }

        public String getLogin() {
            return login;
        }

        public String getFullName() {
            return fullName;
        }

        public String getRole() {
            return role;
        }

        @Override
        public Collection<? extends GrantedAuthority> getAuthorities() {
            return authorities;
        }

        @Override
        public String getPassword() {
            return passwordHash;
        }

        @Override
        public String getUsername() {
            return login;
        }

        @Override
        public boolean isAccountNonExpired() {
            return true;
        }

        @Override
        public boolean isAccountNonLocked() {
            return true;
        }

        @Override
        public boolean isCredentialsNonExpired() {
            return true;
        }

        @Override
        public boolean isEnabled() {
            return active;
        }
    }
}
