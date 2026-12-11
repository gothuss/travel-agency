package ru.finuniversity.travel;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

class AccountServiceTest {
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final AccountService service = new AccountService(accounts, encoder, "admin");

    @Test
    void initialAdminIsCreatedOnceAndRequiresAStrongPassword() {
        service.bootstrapAdmin("");
        assertThatThrownBy(() -> service.bootstrapAdmin("short")).isInstanceOf(IllegalArgumentException.class);
        when(encoder.encode("example-password")).thenReturn("hash");
        when(accounts.existsByLogin("admin")).thenReturn(false, true);
        service.bootstrapAdmin("example-password");
        service.bootstrapAdmin("other-password");
        ArgumentCaptor<Account> account = ArgumentCaptor.forClass(Account.class);
        verify(accounts).save(account.capture());
        assertThat(account.getValue().role).isEqualTo(Role.ADMIN);
        assertThat(account.getValue().passwordHash).isEqualTo("hash");
    }

    @Test
    void registrationRejectsReservedNamesAndConcurrentDuplicates() {
        assertThatThrownBy(() -> service.register(new RegistrationForm("Имя", "Admin", "test-pass-1")))
                .hasMessageContaining("занято");
        when(accounts.existsByLogin("existing")).thenReturn(true);
        assertThatThrownBy(() -> service.register(new RegistrationForm("Имя", "Existing", "test-pass-1")))
                .hasMessageContaining("занято");
        assertThatThrownBy(() -> service.register(new RegistrationForm("Имя", "new", "ш".repeat(40))))
                .hasMessageContaining("72 байт");
        when(accounts.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));
        assertThatThrownBy(() -> service.register(new RegistrationForm("Имя", "new", "test-pass-1")))
                .hasMessageContaining("занято");
    }

    @Test
    void protectedAccountsCannotBeDemoted() {
        Account admin = new Account("admin", "Имя", "hash", Role.ADMIN);
        when(accounts.findById(1L)).thenReturn(Optional.of(admin));
        assertThatThrownBy(() -> service.changeRole("other", 1L, Role.MANAGER)).hasMessageContaining("защищена");
        assertThatThrownBy(() -> service.changeRole("admin", 1L, Role.CLIENT)).hasMessageContaining("защищена");
        assertThatThrownBy(() -> service.changeRole("admin", 99L, Role.CLIENT)).hasMessage("Пользователь не найден");
        assertThatThrownBy(() -> service.loadUserByUsername("unknown")).isInstanceOf(UsernameNotFoundException.class);
    }
}

