import { buildQuery, request } from './client'
import type { Recomendacoes } from './types'

/** A IA analisa as avaliações do usuário do token; pode levar alguns segundos. */
export const pedirRecomendacoes = (quantidade = 5) =>
  request<Recomendacoes>(`/ia/recomendacoes${buildQuery({ quantidade })}`)
