package br.com.toppower.erp_toppower.config;

import br.com.toppower.erp_toppower.common.context.OrganizationContext;
import jakarta.persistence.EntityManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Aspect que habilita o filtro Hibernate {@code organizationFilter} em toda
 * chamada a um repositório Spring Data, garantindo que <b>toda</b> query
 * JPQL/Criteria sobre entidades {@code OrganizationScopedEntity} receba
 * automaticamente {@code WHERE organization_id = :organizationId}.
 *
 * <p>Funciona interceptando qualquer bean que implemente
 * {@code org.springframework.data.repository.Repository} (base de todos os
 * repositórios Spring Data). O filtro usa o {@link OrganizationContext}
 * na mesma sessão Hibernate em que o repositório executa a operação.</p>
 *
 * <p><b>Limitações (anotar no código para futuros mantenedores):</b></p>
 * <ul>
 *   <li>Não filtra queries nativas ({@code nativeQuery=true}) — o filtro
 *       Hibernate também cobre cargas por chave primária. Consultas nativas
 *       que retornam dados de negócio precisam aplicar o escopo.</li>
 *   <li>Não cobre uso direto de {@link EntityManager} (fora de repositórios
 *       Spring Data) — se surgir, habilitar o filtro manualmente.</li>
 *   <li>O filtro só é habilitado quando {@link OrganizationContext#get()} está
 *       setado (requisição autenticada com header {@code X-Organization-Id}).
 *       Em contextos sem Organization (bootstrap/seed, admin sem header ativo),
 *       o filtro fica desabilitado e <b>todas</b> as linhas são visíveis.</li>
 * </ul>
 */
@Aspect
@Component
public class OrganizationFilterAspect {

    private final EntityManager entityManager;
    private final TransactionTemplate transactionTemplate;

    public OrganizationFilterAspect(EntityManager entityManager, PlatformTransactionManager transactionManager) {
        this.entityManager = entityManager;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Around("execution(* org.springframework.data.repository.Repository+.*(..))")
    public Object applyOrganizationFilter(ProceedingJoinPoint invocation) throws Throwable {
        Long organizationId = OrganizationContext.get();
        if (organizationId == null) {
            return invocation.proceed();
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            enableOrganizationFilter(organizationId);
            return invocation.proceed();
        }

        // Chamadas avulsas também precisam compartilhar a sessão com o repositório.
        return transactionTemplate.execute(status -> {
            enableOrganizationFilter(organizationId);
            try {
                return invocation.proceed();
            } catch (RuntimeException | Error ex) {
                throw ex;
            } catch (Throwable ex) {
                throw new IllegalStateException("Falha ao executar operação do repositório.", ex);
            }
        });
    }

    private void enableOrganizationFilter(Long organizationId) {
        Session session = entityManager.unwrap(Session.class);
        var filter = session.getEnabledFilter("organizationFilter");
        if (filter == null) {
            filter = session.enableFilter("organizationFilter");
        }
        filter.setParameter("organizationId", organizationId);
    }
}