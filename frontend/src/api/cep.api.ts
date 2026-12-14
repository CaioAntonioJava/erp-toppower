import api from './client'
import type { CepResponse } from '../types/cep'

const BASE = '/api/v1/ceps'

/**
 * Consulta o endereço por CEP na base local carregada pelo backend.
 *
 * @param cep CEP em formato 00000-000 ou 8 dígitos.
 * @throws {ApiError} 404 se o CEP não existir na base local;
 *         400 se o formato for inválido.
 */
export async function getCep(cep: string): Promise<CepResponse> {
  const { data } = await api.get<CepResponse>(`${BASE}/${cep}`)
  return data
}
