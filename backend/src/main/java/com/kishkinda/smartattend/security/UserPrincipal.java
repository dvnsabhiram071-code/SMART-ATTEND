package com.kishkinda.smartattend.security;

import com.kishkinda.smartattend.entity.Enums.AccountStatus;
import com.kishkinda.smartattend.entity.Enums.Role;
import com.kishkinda.smartattend.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class UserPrincipal implements UserDetails {
    private final Long id;
    private final String userCode;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final Role role;
    private final AccountStatus status;
    private final boolean mustChangePassword;
    private final boolean passwordChangeOnlySession;
    private final Collection<? extends GrantedAuthority> authorities;

    public UserPrincipal(User user) {
        this(user, false);
    }

    public UserPrincipal(User user, boolean passwordChangeOnlySession) {
        this.id = user.getId();
        this.userCode = user.getUserCode();
        this.email = user.getEmail();
        this.fullName = user.getFullName();
        this.passwordHash = user.getPasswordHash();
        this.role = user.getRole();
        this.status = user.getStatus();
        this.mustChangePassword = user.isMustChangePassword();
        this.passwordChangeOnlySession = passwordChangeOnlySession || user.isMustChangePassword();
        if (this.passwordChangeOnlySession) {
            this.authorities = List.of(new SimpleGrantedAuthority("ROLE_PASSWORD_CHANGE_REQUIRED"));
        } else {
            this.authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        }
    }

    public Long getId() { return id; }
    public String getUserCode() { return userCode; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public Role getRole() { return role; }
    public AccountStatus getStatus() { return status; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public boolean isPasswordChangeOnlySession() { return passwordChangeOnlySession; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() { return authorities; }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public String getUsername() { return userCode; }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return status != AccountStatus.LOCKED; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() {
        if (status == AccountStatus.ACTIVE) {
            return true;
        }
        return status == AccountStatus.PENDING_ACTIVATION && mustChangePassword;
    }
}
