package br.com.toppower.erp_toppower.cep.bootstrap;

import br.com.toppower.erp_toppower.cep.dto.CepImportResult;
import br.com.toppower.erp_toppower.cep.repository.CepRepository;
import br.com.toppower.erp_toppower.cep.service.CepImportService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.StandardEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CepBootstrapRunnerTest {

    @Configuration(proxyBeanMethods = false)
    @PropertySource("classpath:application.properties")
    @Import(CepBootstrapRunner.class)
    static class Configuracao {
    }

    private final CepRepository repositorio = mock(CepRepository.class);
    private final CepImportService importador = mock(CepImportService.class);
    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withInitializer(app -> app.getEnvironment().getPropertySources()
                    .remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME))
            .withUserConfiguration(Configuracao.class)
            .withBean(CepRepository.class, () -> repositorio)
            .withBean(CepImportService.class, () -> importador);

    @Test
    void importaPorPadraoQuandoATabelaEstaVazia() {
        when(importador.importFromCsv(false)).thenReturn(new CepImportResult(1, 1, 0, 0, 1));

        contexto.run(app -> {
            app.getBean(CepBootstrapRunner.class).run();
            verify(importador).importFromCsv(false);
        });
    }

    @Test
    void preservaOsCepsJaCarregados() {
        when(repositorio.existsByCepIsNotNull()).thenReturn(true);

        contexto.run(app -> {
            app.getBean(CepBootstrapRunner.class).run();
            verifyNoInteractions(importador);
        });
    }

    @Test
    void permiteDesativarACargaPeloAmbiente() {
        contexto.withPropertyValues("CEP_AUTO_IMPORT=false").run(app -> {
            assertThat(app).doesNotHaveBean(CepBootstrapRunner.class);
            verifyNoInteractions(repositorio, importador);
        });
    }
}
