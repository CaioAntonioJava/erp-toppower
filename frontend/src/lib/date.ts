/**
 * Helpers de data compartilhados.
 *
 * Centraliza funções que eram duplicadas em `BoletoFormModal` e
 * `BoletosListPage`: `todayIso`, `addDaysIso`, `firstOfMonthIso`,
 * `firstOfPrevMonthIso`, `lastOfPrevMonthIso`.
 *
 * O dia de referência segue o relógio do ERP. Depois disso, trabalhamos
 * apenas com componentes de calendário, sem converter datas para UTC.
 */
const calendario = new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'America/Sao_Paulo',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
})

/** Formata um Date no fuso local como ISO (yyyy-MM-dd). */
function toIso(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/**
 * Interpreta uma string ISO só-data (`yyyy-MM-dd`) no fuso local.
 */
function fromIso(iso: string): Date {
  return new Date(`${iso}T00:00:00`)
}

/**
 * Retorna hoje no formato ISO (yyyy-MM-dd).
 */
export function todayIso(): string {
  return calendario.format(new Date())
}

/**
 * Retorna (hoje + dias) no formato ISO (yyyy-MM-dd). Dias negativos = passado.
 */
export function addDaysIso(days: number): string {
  const d = fromIso(todayIso())
  d.setDate(d.getDate() + days)
  return toIso(d)
}

/**
 * Retorna uma data ISO (yyyy-MM-dd) deslocada em N dias. Dias negativos =
 * passado. Interpretada no fuso local, preservando o dia da string.
 */
export function addDaysToIso(iso: string, days: number): string {
  const d = fromIso(iso)
  d.setDate(d.getDate() + days)
  return toIso(d)
}

/**
 * Primeiro dia do mês atual no formato ISO.
 */
export function firstOfMonthIso(): string {
  const now = fromIso(todayIso())
  return toIso(new Date(now.getFullYear(), now.getMonth(), 1))
}

/**
 * Primeiro dia do mês anterior no formato ISO.
 */
export function firstOfPrevMonthIso(): string {
  const now = fromIso(todayIso())
  return toIso(new Date(now.getFullYear(), now.getMonth() - 1, 1))
}

/**
 * Último dia do mês anterior no formato ISO.
 */
export function lastOfPrevMonthIso(): string {
  const now = fromIso(todayIso())
  return toIso(new Date(now.getFullYear(), now.getMonth(), 0))
}
