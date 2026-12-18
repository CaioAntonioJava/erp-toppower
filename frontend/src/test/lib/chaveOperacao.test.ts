import { expect, it } from 'vitest'
import { chaveOperacao } from '../../lib/chaveOperacao'

it('gera um UUID v4 distinto para cada nova operação', () => {
  const chave = chaveOperacao()
  expect(chave).toMatch(/^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/)
  expect(chaveOperacao()).not.toBe(chave)
})
