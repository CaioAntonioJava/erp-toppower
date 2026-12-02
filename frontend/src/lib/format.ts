/**
 * Formatadores compartilhados de data e moeda.
 *
 * Centraliza a formatação usada nos dashboards e listagens (até agora cada
 * página redefinia seu próprio `formatDate`/`Intl.NumberFormat`). Mantém o
 * padrão `pt-BR` e o fuso `America/Sao_Paulo` adotado no backend.
 */

const currencyFormatter = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
})

/**
 * Formata um valor numérico como moeda brasileira (R$ 1.234,56).
 * Retorna string vazia para valores nulos/não finitos.
 */
export function formatCurrency(value: number | null | undefined): string {
  if (value == null || !Number.isFinite(value)) return ''
  return currencyFormatter.format(value)
}

/**
 * Interpreta um valor de data preservando o dia informado.
 *
 * Strings no formato só-data (`yyyy-MM-dd`) são parseadas pelo JS como UTC
 * meia-noite; em fusos negativos (ex.: UTC-3) isso desloca a exibição para o
 * dia anterior. Aqui elas são convertidas no fuso local (`T00:00:00`).
 * Datas/horas completas (com ou sem `Z`) seguem o parse nativo.
 */
function toDate(value: string | Date): Date {
  if (value instanceof Date) return value
  if (/^\d{4}-\d{2}-\d{2}$/.test(value)) return new Date(`${value}T00:00:00`)
  return new Date(value)
}

/**
 * Formata uma data ISO (ou Date) no padrão brasileiro dd/mm/aaaa.
 * Retorna `placeholder` para valores nulos/inválidos ('' por padrão;
 * telas que exibem "—" usam o segundo argumento).
 */
export function formatDate(
  value: string | Date | null | undefined,
  placeholder: string = '',
): string {
  if (value == null || value === '') return placeholder
  const d = toDate(value)
  if (Number.isNaN(d.getTime())) return placeholder
  return d.toLocaleDateString('pt-BR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  })
}

/**
 * Formata uma data ISO (ou Date) com hora (dd/mm/aaaa hh:mm).
 * Retorna `placeholder` para valores nulos/inválidos ('' por padrão;
 * telas que exibem "—" usam o segundo argumento).
 */
export function formatDateTime(
  value: string | Date | null | undefined,
  placeholder: string = '',
): string {
  if (value == null || value === '') return placeholder
  const d = toDate(value)
  if (Number.isNaN(d.getTime())) return placeholder
  return d.toLocaleString('pt-BR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}
