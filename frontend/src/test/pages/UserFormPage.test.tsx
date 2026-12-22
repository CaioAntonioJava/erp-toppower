import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import { createUser } from '../../api/user.api'
import { listAll } from '../../api/organization.api'
import { UserFormPage } from '../../pages/UserFormPage'

vi.mock('../../api/user.api', () => ({ createUser: vi.fn() }))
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

it('exige empresa e envia os vínculos junto com o cadastro', async () => {
  vi.mocked(listAll).mockResolvedValue([{
    id: 7, corporateName: 'Empresa Teste', tradeName: 'Teste', cnpj: '12345678000100',
    status: 'ATIVO', proposalPrefix: 'PT', contractPrefix: 'CT',
  }])
  abrirCadastro()
  const empresa = await screen.findByRole('checkbox', { name: /Empresa Teste/ })
  const botao = screen.getByRole('button', { name: /Cadastrar usuário/ })
  fireEvent.change(screen.getByPlaceholderText('nome@empresa.com.br'), { target: { value: 'teste@example.com' } })
  for (const campo of document.querySelectorAll('input[type=password]')) {
    fireEvent.change(campo, { target: { value: 'SenhaTeste123!' } })
  }
  fireEvent.click(botao)
  expect(screen.getByText('Selecione pelo menos uma empresa ativa.')).toBeInTheDocument()
  expect(createUser).not.toHaveBeenCalled()
  fireEvent.click(empresa)
  fireEvent.click(botao)
  expect(createUser).toHaveBeenCalledExactlyOnceWith(expect.objectContaining({ organizationIds: [7] }))
})

it('substitui o carregamento pela mensagem de erro da consulta', async () => {
  vi.mocked(listAll).mockRejectedValue({ response: { data: { message: 'Falha ao listar empresas' } } })
  abrirCadastro()
  expect(await screen.findByText('Falha ao listar empresas')).toBeInTheDocument()
  expect(screen.queryByText(/Carregando empresas/)).toBeNull()
})
