import { describe, it, expect } from 'vitest'
import { MODULES, MODULE_SECTIONS } from '../../lib/modules'

describe('MODULES', () => {
  it('contém todos os 17 módulos', () => {
    expect(MODULES).toHaveLength(17)
  })

  it('cada módulo tem key, label, section e to', () => {
    for (const m of MODULES) {
      expect(m.key).toBeTruthy()
      expect(m.label).toBeTruthy()
      expect(m.section).toBeTruthy()
      expect(m.to).toBeTruthy()
    }
  })

  it('agrupa módulos em 3 seções', () => {
    const sections = new Set(MODULES.map((m) => m.section))
    expect(sections.has('Cadastros')).toBe(true)
    expect(sections.has('Comercial')).toBe(true)
    expect(sections.has('Financeiro')).toBe(true)
  })

  it('registra o financeiro de contratos na seção Financeiro', () => {
    const found = MODULES.find((m) => m.key === 'MODULE_CONTRACT_FINANCES')
    expect(found).toBeDefined()
    expect(found?.label).toBe('Financeiro de Contratos')
    expect(found?.section).toBe('Financeiro')
    expect(found?.to).toBe('/contract-finances')
  })
})

describe('MODULE_SECTIONS', () => {
  it('contém as 3 seções na ordem correta', () => {
    expect(MODULE_SECTIONS).toEqual(['Cadastros', 'Comercial', 'Financeiro'])
  })
})

