package br.com.toppower.erp_toppower.auth.bootstrap;

import br.com.toppower.erp_toppower.organization.entity.Organization;
import br.com.toppower.erp_toppower.organization.repository.OrganizationRepository;
import br.com.toppower.erp_toppower.user.entity.User;
import br.com.toppower.erp_toppower.user.enums.Role;
import br.com.toppower.erp_toppower.user.repository.UserRepository;
import br.com.toppower.erp_toppower.userorganization.entity.UserOrganization;
import br.com.toppower.erp_toppower.userorganization.repository.UserOrganizationRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BootstrapRunnerTest {

    private final UserRepository usuarios = mock(UserRepository.class);
    private final OrganizationRepository empresas = mock(OrganizationRepository.class);
    private final UserOrganizationRepository vinculos = mock(UserOrganizationRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);

    private BootstrapRunner criarRunner(String senhaAdmin, String senhaGerente) {
        return new BootstrapRunner(usuarios, empresas, vinculos, encoder,
                "admin@toppower.com.br", senhaAdmin, "caio@toppower.com.br", senhaGerente, true);
    }

    @Test
    void criaDuasContasComAcessoAsEmpresasDaTopPower() {
        var engenharia = new Organization();
        var materiais = new Organization();
        when(empresas.findByCnpj("13.433.616/0001-06")).thenReturn(Optional.of(engenharia));
        when(empresas.findByCnpj("59.530.698/0001-08")).thenReturn(Optional.of(materiais));
        when(usuarios.save(any(User.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        when(encoder.encode("teste-admin")).thenReturn("hash-admin");
        when(encoder.encode("teste-gerente")).thenReturn("hash-gerente");

        criarRunner("teste-admin", "teste-gerente").run();

        var contas = ArgumentCaptor.forClass(User.class);
        verify(usuarios, times(2)).save(contas.capture());
        var admin = contas.getAllValues().get(0);
        var gerente = contas.getAllValues().get(1);
        assertEquals("admin@toppower.com.br", admin.getEmail());
        assertEquals(Role.ROLE_ADMIN, admin.getRole());
        assertEquals("hash-admin", admin.getPassword());
        assertEquals("caio@toppower.com.br", gerente.getEmail());
        assertEquals(Role.ROLE_MANAGER, gerente.getRole());
        assertEquals("hash-gerente", gerente.getPassword());

        var acessos = ArgumentCaptor.forClass(UserOrganization.class);
        verify(vinculos, times(3)).save(acessos.capture());
        var lista = acessos.getAllValues();
        assertTrue(lista.stream().allMatch(v -> v.getRole() == v.getUser().getRole()));
        assertTrue(lista.stream().anyMatch(v -> v.getUser() == admin && v.getOrganization() == engenharia && v.isDefault()));
        assertTrue(lista.stream().anyMatch(v -> v.getUser() == gerente && v.getOrganization() == engenharia));
        assertTrue(lista.stream().anyMatch(v -> v.getUser() == gerente && v.getOrganization() == materiais));
    }

    @Test
    void naoAlteraContasNemExigeSenhasAoReiniciar() {
        when(usuarios.count()).thenReturn(2L);
        criarRunner("", "").run();
        verify(usuarios, never()).save(any());
        verifyNoInteractions(empresas, vinculos, encoder);
    }

    @Test
    void semSenhaDoGerenteNaoCriaContasParcialmente() {
        assertThrows(IllegalStateException.class, () -> criarRunner("teste-admin", "").run());
        verify(usuarios, never()).save(any());
        verifyNoInteractions(empresas, vinculos, encoder);
    }
}
