package br.com.toppower.erp_toppower.cep.bootstrap;

import br.com.toppower.erp_toppower.cep.dto.CepImportResult;
import br.com.toppower.erp_toppower.cep.repository.CepRepository;
import br.com.toppower.erp_toppower.cep.service.CepImportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Importa a base de referência de CEPs na inicialização se a tabela estiver vazia.
 * Defina {@code CEP_AUTO_IMPORT=false} para usar apenas a importação manual.
 */
@Component
@ConditionalOnProperty(name = "app.cep.import.auto", havingValue = "true", matchIfMissing = true)
@Order(20)
public class CepBootstrapRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(CepBootstrapRunner.class);

    private final CepRepository cepRepository;
    private final CepImportService cepImportService;

    public CepBootstrapRunner(CepRepository cepRepository, CepImportService cepImportService) {
        this.cepRepository = cepRepository;
        this.cepImportService = cepImportService;
    }

    @Override
    public void run(String... args) {
        try {
            if (cepRepository.existsByCepIsNotNull()) {
                log.debug("A base de CEPs já contém registros. Importação dispensada.");
                return;
            }
            log.info("Base de CEPs vazia. Iniciando a importação do CSV.");
            CepImportResult result = cepImportService.importFromCsv(false);
            log.info("Importação automática de CEPs concluída. {} inseridos, {} duplicados, {} erros, {} ms.",
                    result.imported(), result.duplicatesIgnored(), result.errors(), result.durationMs());
        } catch (Exception e) {
            log.warn("Falha na importação automática de CEPs. Tente novamente em POST /api/v1/ceps/import. {}", e.getMessage());
        }
    }
}
