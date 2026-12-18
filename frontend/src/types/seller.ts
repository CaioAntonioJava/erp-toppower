/** Tipos do módulo de vendedores (pessoas físicas). Espelham os DTOs do backend. */
import type { RegistrationStatus } from './registration'

// Re-exporta para permitir que callers importem tudo de um lugar.
export type { RegistrationStatus }

/**
 * Resposta de vendedor. Espelha br.com.toppower...seller.dto.SellerResponse.
 * Vendedores não possuem endereço — apenas dados pessoais + percentual de comissão.
 */
export interface SellerResponse {
  id: number
  name: string
  email: string | null
  phone: string | null
  cpf: string | null
  /** Percentual de comissão (0,00% a 100,00%). */
  commissionRate: number | null
  status: RegistrationStatus
  createdAt: string
  updatedAt: string
  createdBy: string | null
  updatedBy: string | null
}

/** Corpo de POST /api/v1/sellers. */
export interface SellerCreateRequest {
  name: string
  email?: string | null
  phone?: string | null
  cpf?: string | null
  commissionRate?: number | null
  status?: RegistrationStatus
}

/** No PATCH, uma string vazia remove o CPF, telefone ou e-mail anterior. */
export interface SellerUpdateRequest {
  name?: string
  email?: string
  phone?: string
  cpf?: string
  commissionRate?: number | null
  status?: RegistrationStatus
}

/** Filtros suportados na listagem de vendedores. */
export interface SellerFilters {
  status?: RegistrationStatus | 'ALL'
  page?: number
  size?: number
}
