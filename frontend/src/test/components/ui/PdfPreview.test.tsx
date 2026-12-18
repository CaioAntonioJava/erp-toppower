import { fireEvent, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { PdfPreview } from '../../../components/ui/PdfPreview'

describe('PdfPreview', () => {
  afterEach(() => {
    vi.restoreAllMocks()
    vi.unstubAllGlobals()
  })

  it('usa o mesmo documento para exibir, imprimir e baixar um contrato', async () => {
    const arquivo = { blob: new Blob(['%PDF-'], { type: 'application/pdf' }), filename: 'contrato.pdf' }
    const buscar = vi.fn().mockResolvedValue(arquivo)
    // O jsdom não implementa navegação de iframe para URLs de Blob.
    const url = new URL('/contrato.pdf', window.location.href).href
    const criar = vi.fn().mockReturnValue(url)
    const revogar = vi.fn()
    vi.stubGlobal('URL', class extends URL {
      static createObjectURL = criar
      static revokeObjectURL = revogar
    })
    const { unmount } = render(<PdfPreview title="Contrato CT-001" fetcher={buscar} />)
    const imprimir = screen.getByRole('button', { name: 'Imprimir' })
    expect(imprimir).toBeDisabled()

    const quadro = await screen.findByTitle<HTMLIFrameElement>('Contrato CT-001')
    expect(criar).toHaveBeenCalledWith(arquivo.blob)
    expect(quadro.src).toBe(url)
    const imprimirPdf = vi.fn()
    Object.defineProperty(quadro, 'contentWindow', {
      value: { focus: vi.fn(), print: imprimirPdf },
    })
    fireEvent.click(imprimir)
    expect(imprimirPdf).toHaveBeenCalledOnce()

    const baixar = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {})
    fireEvent.click(screen.getByRole('button', { name: 'Baixar PDF' }))
    expect(baixar.mock.contexts[0]).toMatchObject({ href: quadro.src, download: arquivo.filename })
    expect(buscar).toHaveBeenCalledOnce()
    unmount()
    expect(revogar).toHaveBeenCalledWith(url)
  })
})
