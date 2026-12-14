package br.com.toppower.erp_toppower.cep.service;

import br.com.toppower.erp_toppower.cep.repository.CepRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CepImportServiceTest {

    @Test
    void gravaLotesCompletosEParciaisEDistingueDuplicatasDeErros(@TempDir Path pasta) throws Exception {
        var arquivo = Files.writeString(pasta.resolve("ceps.csv"), """
                cep;state;city;neighborhood;street
                01001000;SP;São Paulo;Sé;Praça da Sé
                01001-000;SP;São Paulo;Sé;Praça da Sé
                123;SP;São Paulo;;
                13170023;SP;Sumaré;Centro;Avenida Rebouças
                """);
        var jdbc = mock(JdbcTemplate.class);
        var servico = new CepImportService(mock(CepRepository.class), jdbc);
        ReflectionTestUtils.setField(servico, "csvPath", arquivo.toString());
        ReflectionTestUtils.setField(servico, "batchSize", 2);
        var lotes = new ArrayList<PreparedStatement>();
        when(jdbc.update(anyString(), any(PreparedStatementSetter.class))).thenAnswer(chamada -> {
            var comando = mock(PreparedStatement.class);
            chamada.getArgument(1, PreparedStatementSetter.class).setValues(comando);
            lotes.add(comando);
            return 1;
        });

        var resultado = servico.importFromCsv(false);

        assertThat(resultado.totalLines()).isEqualTo(4);
        assertThat(resultado.imported()).isEqualTo(2);
        assertThat(resultado.duplicatesIgnored()).isEqualTo(1);
        assertThat(resultado.errors()).isEqualTo(1);

        assertThat(lotes).hasSize(2);
        verify(lotes.get(0)).setObject(1, "01001000");
        verify(lotes.get(0)).setObject(8, "01001000");
        verify(lotes.get(1)).setObject(1, "13170023");
        verify(lotes.get(1)).setObject(2, "Avenida Rebouças");
    }
}
