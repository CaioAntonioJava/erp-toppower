/** Tipos do módulo de contratos. Espelham os DTOs do backend. */
import type { PaymentCondition } from './quotation'
import type { RegistrationStatus } from './registration'

// Re-exporta para permitir que callers importem tudo de um lugar.
export type { RegistrationStatus }
// Re-exporta o tipo de condição de pagamento (domínio compartilhado com sales).
export type { PaymentCondition }

/**
 * Status do contrato. Diferente de outros cadastros (que usam apenas
 * RegistrationStatus = ATIVO | INATIVO), o contrato tem um terceiro
 * estado CONCLUIDO (execução finalizada), espelhando o ciclo da
 * proposta técnica.
 */
export type ContractStatus = RegistrationStatus | 'CONCLUIDO'

/** Tipo do cliente: CUSTOMER (PF) ou COMPANY (PJ). */
export type ContractClientType = 'CUSTOMER' | 'COMPANY'

/** Resposta de busca de cliente (PF/PJ) para seleção no contrato.
 *  Espelha br.com.toppower...quotation.dto.ClientSummaryResponse. */
export interface ClientSummaryResponse {
  type: ContractClientType
  id: number
  code: string
  name: string
  document: string
}

/** Resposta de contrato. Espelha br.com.toppower...contract.dto.ContractResponse. */
export interface ContractResponse {
  id: number
  prefix: string
  sequence: number
  year: number
  /** Código formatado completo (ex.: "CL-001-2026"). */
  code: string
  customerId: number | null
  companyId: number | null
  clientType: ContractClientType | null
  clientName: string | null
  clientCode: string | null
  title: string
  description: string | null
  status: ContractStatus
  /** Data de vigência (yyyy-MM-dd). */
  validityDate: string
  /** Preço do contrato (em reais). Valor informativo, não exibido no PDF. */
  price: number
  /** Condição de pagamento (domínio compartilhado com proposals). Pode ser null. */
  paymentCondition: PaymentCondition | null
  /** Data de entrega (conclusão, yyyy-MM-dd). Nula enquanto não concluído. */
  deliveryDate: string | null
  createdAt: string
  updatedAt: string
  createdBy: string | null
  updatedBy: string | null
  /** Cláusulas do contrato, ordenadas por número. */
  clauses: ContractClauseResponse[]
}

/** Cláusula de contrato (resposta). Espelha ContractClauseResponse do backend. */
export interface ContractClauseResponse {
  id: number
  clauseNumber: number
  title: string
  content: string | null
  serviceTemplateId: number | null
  createdAt: string
  updatedAt: string
}

/** Cláusula de contrato (request). Enviada em create/update. */
export interface ContractClauseRequest {
  clauseNumber: number
  title: string
  content?: string | null
  /** ID do ServiceTemplate (apenas cláusula 1). */
  serviceTemplateId?: number | null
}

/** Corpo de POST /api/v1/contracts. Todos os campos são opcionais — o
 * backend preenche title (default) e description (template da Organization)
 * quando omitidos, e gera o código comercial automaticamente.
 * Deve referenciar exatamente um cliente: customerId (PF) ou companyId (PJ). */
export interface ContractCreateRequest {
  customerId?: number | null
  companyId?: number | null
  title?: string
  description?: string
  /** Data de vigência (yyyy-MM-dd). Quando omitida, o backend usa a data atual. */
  validityDate?: string
  /** Preço do contrato (em reais). Obrigatório na criação. Não exibido no PDF. */
  price?: number
  /** Condição de pagamento (opcional). Omitir para não enviar. */
  paymentCondition?: PaymentCondition | null
  /** Cláusulas do contrato. Omitir para o backend pré-preencher as 11 padrão. */
  clauses?: ContractClauseRequest[]
}

/** Corpo de PATCH /api/v1/contracts/{id}. Campos opcionais. O código
 * comercial não é alterável. O cliente pode ser alterado. */
export interface ContractUpdateRequest {
  customerId?: number | null
  companyId?: number | null
  title?: string
  description?: string
  status?: ContractStatus
  /** Data de vigência (yyyy-MM-dd). */
  validityDate?: string
  /** Preço do contrato (em reais). Não exibido no PDF. */
  price?: number
  /** Condição de pagamento. null/omitir = manter a atual. */
  paymentCondition?: PaymentCondition | null
  /** Cláusulas. null = manter; lista (inclusive vazia) = substituição completa. */
  clauses?: ContractClauseRequest[] | null
}

/** Resposta de GET /api/v1/contracts/next-code. */
export interface ContractNextCodeResponse {
  prefix: string
  sequence: number
  year: number
  /** Código formatado completo (ex.: "CL-001-2026"). */
  code: string
  /** Título padrão que seria atribuído ao contrato. */
  defaultTitle: string
  /** Data de vigência padrão (data atual, yyyy-MM-dd). */
  defaultValidityDate: string
  /** Descrição padrão (template HTML da Organization ativa). Pode ser null. */
  defaultDescription: string | null
}

/** Filtros combináveis da listagem/busca de contratos. Todos opcionais. */
export interface ContractFilters {
  query?: string
  status?: ContractStatus | 'ALL'
  /** Início do intervalo de vigência (yyyy-MM-dd, inclusive). */
  from?: string
  /** Fim do intervalo de vigência (yyyy-MM-dd, inclusive). */
  to?: string
  /** Ano da data de vigência. */
  year?: number
  /** Tipo de cliente (CUSTOMER = PF, COMPANY = PJ). */
  clientType?: ContractClientType
  page?: number
  size?: number
}