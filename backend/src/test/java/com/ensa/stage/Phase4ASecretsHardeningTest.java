package com.ensa.stage;

import com.ensa.stage.config.DataInitializer;
import com.ensa.stage.model.Coordinateur;
import com.ensa.stage.model.Filiere;
import com.ensa.stage.repository.AnneeUniversitaireRepository;
import com.ensa.stage.repository.CoordinateurRepository;
import com.ensa.stage.repository.FiliereRepository;
import com.ensa.stage.repository.ParametreConfigRepository;
import com.ensa.stage.repository.SalleRepository;
import com.ensa.stage.security.JwtService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Phase4ASecretsHardeningTest {

    private JwtService newJwtService(String secret) {
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "secret", secret);
        ReflectionTestUtils.setField(service, "expirationMs", 3_600_000L);
        return service;
    }

    @Test
    void jwtSecret_rejectsNullBlankShortPlaceholderAndLowEntropy() {
        assertThatThrownBy(() -> newJwtService(null).validateSecret())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");

        assertThatThrownBy(() -> newJwtService("   ").validateSecret())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");

        String shortSecret = "too-short-secret-123";
        assertThatThrownBy(() -> newJwtService(shortSecret).validateSecret())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes")
                .hasMessageNotContaining(shortSecret);

        String placeholder = "replace-with-a-random-base64-secret-at-least-32-bytes";
        assertThatThrownBy(() -> newJwtService(placeholder).validateSecret())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholder")
                .hasMessageNotContaining(placeholder);

        String repeated = "A".repeat(48);
        assertThatThrownBy(() -> newJwtService(repeated).validateSecret())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("weak")
                .hasMessageNotContaining(repeated);
    }

    @Test
    void jwtSecret_acceptsStrongRandomSecretAndValidatesToken() {
        String strongSecret = UUID.randomUUID() + "-" + UUID.randomUUID();
        JwtService service = newJwtService(strongSecret);
        service.validateSecret();

        String token = service.generateToken("user@ensa.ma", "ETUDIANT", 42L);
        UserDetails user = User.withUsername("user@ensa.ma").password("unused").roles("ETUDIANT").build();

        assertThat(service.extractUsername(token)).isEqualTo("user@ensa.ma");
        assertThat(service.isTokenValid(token, user)).isTrue();
    }

    private DataInitializer newDataInitializer(
            FiliereRepository filiereRepo,
            CoordinateurRepository coordRepo,
            PasswordEncoder passwordEncoder,
            String bootstrapPassword) {
        ParametreConfigRepository paramRepo = mock(ParametreConfigRepository.class);
        AnneeUniversitaireRepository anneeRepo = mock(AnneeUniversitaireRepository.class);
        SalleRepository salleRepo = mock(SalleRepository.class);

        when(paramRepo.count()).thenReturn(15L);
        when(anneeRepo.count()).thenReturn(1L);
        when(salleRepo.count()).thenReturn(4L);

        Filiere iid = Filiere.builder().id(1L).code("IID").libelle("Ingénierie Informatique et Données").anneeFinEtude(5).build();
        when(filiereRepo.findByCode(any())).thenReturn(Optional.of(iid));
        when(filiereRepo.findAll()).thenReturn(List.of(iid));

        DataInitializer init = new DataInitializer(filiereRepo, anneeRepo, salleRepo, paramRepo, coordRepo, passwordEncoder);
        ReflectionTestUtils.setField(init, "bootstrapCoordinatorPassword", bootstrapPassword);
        return init;
    }

    @Test
    void coordinatorBootstrap_skipsMissingCoordinatorWhenPasswordAbsent() {
        FiliereRepository filiereRepo = mock(FiliereRepository.class);
        CoordinateurRepository coordRepo = mock(CoordinateurRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(coordRepo.findByFiliereId(1L)).thenReturn(List.of());

        DataInitializer init = newDataInitializer(filiereRepo, coordRepo, encoder, "");
        init.run();

        verify(coordRepo, never()).save(any());
        verify(encoder, never()).encode(any());
    }

    @Test
    void coordinatorBootstrap_rejectsTooShortPasswordWithoutLeakingIt() {
        FiliereRepository filiereRepo = mock(FiliereRepository.class);
        CoordinateurRepository coordRepo = mock(CoordinateurRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(coordRepo.findByFiliereId(1L)).thenReturn(List.of());

        String weakBootstrap = "short123";
        DataInitializer init = newDataInitializer(filiereRepo, coordRepo, encoder, weakBootstrap);

        assertThatThrownBy(init::run)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_BOOTSTRAP_COORDINATOR_PASSWORD")
                .hasMessageNotContaining(weakBootstrap);

        verify(coordRepo, never()).save(any());
    }

    @Test
    void coordinatorBootstrap_createsMissingCoordinatorWithProvidedPassword() {
        FiliereRepository filiereRepo = mock(FiliereRepository.class);
        CoordinateurRepository coordRepo = mock(CoordinateurRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(coordRepo.findByFiliereId(1L)).thenReturn(List.of());

        String suppliedPassword = "TestOnly-" + UUID.randomUUID();
        when(encoder.encode(suppliedPassword)).thenReturn("$2a$10$mockEncodedHash");

        DataInitializer init = newDataInitializer(filiereRepo, coordRepo, encoder, suppliedPassword);
        init.run();

        ArgumentCaptor<Coordinateur> captor = ArgumentCaptor.forClass(Coordinateur.class);
        verify(coordRepo).save(captor.capture());
        verify(encoder).encode(suppliedPassword);
        assertThat(captor.getValue().getEmail()).isEqualTo("coord.iid@ensa.ma");
        assertThat(captor.getValue().getMotDePasseHash()).isEqualTo("$2a$10$mockEncodedHash");
    }

    @Test
    void coordinatorBootstrap_neverOverwritesExistingCoordinatorPassword() {
        FiliereRepository filiereRepo = mock(FiliereRepository.class);
        CoordinateurRepository coordRepo = mock(CoordinateurRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);

        Coordinateur existing = new Coordinateur();
        existing.setEmail("coord.iid@ensa.ma");
        existing.setMotDePasseHash("$2a$10$existingHash");
        when(coordRepo.findByFiliereId(1L)).thenReturn(List.of(existing));

        DataInitializer init = newDataInitializer(filiereRepo, coordRepo, encoder, "TestOnly-" + UUID.randomUUID());
        init.run();

        verify(coordRepo, never()).save(any());
        verify(encoder, never()).encode(any());
        assertThat(existing.getMotDePasseHash()).isEqualTo("$2a$10$existingHash");
    }
}
