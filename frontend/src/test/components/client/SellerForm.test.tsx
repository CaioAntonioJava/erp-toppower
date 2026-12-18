import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { SellerForm } from '../../../components/client/SellerForm'

function prepararCadastro() {
  const salvar = vi.fn().mockResolvedValue(undefined)
  render(<SellerForm onSaveCreate={salvar} onSaveUpdate={vi.fn()} />)
  const nome = screen.getByLabelText<HTMLInputElement>(/Nome completo/)
  const enviar = () => fireEvent.submit(nome.form!)
  return { nome, salvar, enviar }
}

describe('Cadastro de vendedor', () => {
  it('permite cadastrar apenas com o nome completo', async () => {
    const { nome, salvar, enviar } = prepararCadastro()
    expect(nome).toBeRequired()
    for (const campo of ['CPF', 'E-mail', 'Telefone', 'Comissão (%)']) {
      expect(screen.getByLabelText(campo)).not.toBeRequired()
    }
    fireEvent.change(nome, { target: { value: '  Ana Silva  ' } })
    enviar()

    expect(await screen.findByText('Vendedor criado com sucesso!')).toBeInTheDocument()
    expect(salvar).toHaveBeenCalledWith({
      name: 'Ana Silva',
      status: 'ATIVO',
      commissionRate: null,
    })
  })

  it('não aceita nome composto apenas por espaços', () => {
    const { nome, salvar, enviar } = prepararCadastro()
    fireEvent.change(nome, { target: { value: '   ' } })
    enviar()

    expect(screen.getByText('Nome completo é obrigatório.')).toBeInTheDocument()
    expect(salvar).not.toHaveBeenCalled()
  })

  it('valida os campos opcionais quando preenchidos', () => {
    const { nome, salvar, enviar } = prepararCadastro()
    fireEvent.change(nome, { target: { value: 'Ana Silva' } })
    fireEvent.change(screen.getByLabelText('CPF'), { target: { value: '123' } })
    fireEvent.change(screen.getByLabelText('E-mail'), { target: { value: 'invalido' } })
    fireEvent.change(screen.getByLabelText('Telefone'), { target: { value: '11' } })
    enviar()

    expect(screen.getByText('CPF deve conter 11 dígitos.')).toBeInTheDocument()
    expect(screen.getByText('E-mail inválido.')).toBeInTheDocument()
    expect(screen.getByText('Telefone incompleto.')).toBeInTheDocument()
    expect(salvar).not.toHaveBeenCalled()
  })
})
