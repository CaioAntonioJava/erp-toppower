import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import { listAll } from '../../api/organization.api'
import { UserFormPage } from '../../pages/UserFormPage'

vi.mock('../../api/organization.api', () => ({ listAll: vi.fn() }))

function abrirCadastro() {
  render(<MemoryRouter><UserFormPage /></MemoryRouter>)
  expect(screen.getByText(/Carregando empresas/)).toBeInTheDocument()
}

it('permite selecionar uma empresa após carregar a lista', async () => {
  vi.mocked(listAll).mockResolvedValue([{
    id: 1, corporateName: 'Empresa Teste', tradeName: 'Teste', cnpj: '12345678000100',
    status: 'ATIVO', proposalPrefix: 'PT', contractPrefix: 'CT',
  }])
  abrirCadastro()
  const empresa = await screen.findByRole('checkbox', { name: /Empresa Teste/ })
  fireEvent.click(empresa)
  expect(empresa).toBeChecked()
})

it('substitui o carregamento pela mensagem de erro da consulta', async () => {
  vi.mocked(listAll).mockRejectedValue({ response: { data: { message: 'Falha ao listar empresas' } } })
  abrirCadastro()
  expect(await screen.findByText('Falha ao listar empresas')).toBeInTheDocument()
  expect(screen.queryByText(/Carregando empresas/)).toBeNull()
})
