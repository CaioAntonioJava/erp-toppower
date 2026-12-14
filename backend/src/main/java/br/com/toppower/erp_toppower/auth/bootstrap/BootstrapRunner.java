package br.com.toppower.erp_toppower.auth.bootstrap;

import br.com.toppower.erp_toppower.organization.entity.Organization;
import br.com.toppower.erp_toppower.organization.repository.OrganizationRepository;
import br.com.toppower.erp_toppower.user.entity.User;
import br.com.toppower.erp_toppower.user.enums.Role;
import br.com.toppower.erp_toppower.user.repository.UserRepository;
import br.com.toppower.erp_toppower.userorganization.entity.UserOrganization;
import br.com.toppower.erp_toppower.userorganization.repository.UserOrganizationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Cria as contas iniciais nas organizações da V1, sem alterar usuários já cadastrados. */
@Component
@Order(0)
public class BootstrapRunner implements CommandLineRunner {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final UserOrganizationRepository userOrganizationRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String managerEmail;
    private final String managerPassword;
    private final boolean bootstrapEnabled;

    public BootstrapRunner(UserRepository userRepository,
                           OrganizationRepository organizationRepository,
                           UserOrganizationRepository userOrganizationRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${app.bootstrap.admin.email}") String adminEmail,
                           @Value("${app.bootstrap.admin.password}") String adminPassword,
                           @Value("${app.bootstrap.manager.email}") String managerEmail,
                           @Value("${app.bootstrap.manager.password}") String managerPassword,
                           @Value("${app.bootstrap.enabled}") boolean bootstrapEnabled) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.userOrganizationRepository = userOrganizationRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail.trim();
        this.adminPassword = adminPassword;
        this.managerEmail = managerEmail.trim();
        this.managerPassword = managerPassword;
        this.bootstrapEnabled = bootstrapEnabled;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!bootstrapEnabled || userRepository.count() > 0) return;

        if (adminEmail.isBlank() || managerEmail.isBlank() || adminEmail.equalsIgnoreCase(managerEmail)) {
            throw new IllegalStateException("Informe e-mails distintos para o administrador e o gerente.");
        }
        if (adminPassword.isBlank() || managerPassword.isBlank()
                || adminPassword.length() < 8 || managerPassword.length() < 8) {
            throw new IllegalStateException("Defina APP_BOOTSTRAP_ADMIN_PASSWORD e APP_BOOTSTRAP_MANAGER_PASSWORD "
                    + "com pelo menos 8 caracteres cada para criar os usuários iniciais.");
        }

        Organization engenharia = buscarOrganizacao("13.433.616/0001-06");
        Organization materiais = buscarOrganizacao("59.530.698/0001-08");
        User admin = criarUsuario(adminEmail, adminPassword, Role.ROLE_ADMIN);
        User gerente = criarUsuario(managerEmail, managerPassword, Role.ROLE_MANAGER);

        // O administrador já tem acesso global. O vínculo indica a empresa padrão.
        vincular(admin, engenharia, true);
        vincular(gerente, engenharia, false);
        vincular(gerente, materiais, false);
    }

    private Organization buscarOrganizacao(String cnpj) {
        return organizationRepository.findByCnpj(cnpj)
                .orElseThrow(() -> new IllegalStateException("Organização inicial não encontrada: " + cnpj));
    }

    private User criarUsuario(String email, String senha, Role papel) {
        User usuario = new User();
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(senha));
        usuario.setRole(papel);
        return userRepository.save(usuario);
    }

    private void vincular(User usuario, Organization empresa, boolean padrao) {
        UserOrganization vinculo = new UserOrganization();
        vinculo.setUser(usuario);
        vinculo.setOrganization(empresa);
        vinculo.setRole(usuario.getRole());
        vinculo.setDefault(padrao);
        userOrganizationRepository.save(vinculo);
    }
}
