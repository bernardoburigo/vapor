import { useState } from 'react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import { ApiError } from '../api/client'
import { pedirRecomendacoes } from '../api/recomendacoes'
import type { Recomendacao } from '../api/types'
import { useAuth } from '../auth/AuthContext'
import { Alert } from '../components/Alert'
import { Button } from '../components/Button'
import { GameCard, GameCardSkeleton } from '../components/GameCard'
import { useSubmit } from '../lib/useSubmit'

const GRADE = 'grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4'

export function RecommendationsPage() {
  const { logado } = useAuth()
  const local = useLocation()
  const [indicacoes, setIndicacoes] = useState<Recomendacao[] | null>(null)
  const { erro, enviando, executar } = useSubmit()

  if (!logado) return <Navigate to="/login" replace state={{ from: local.pathname }} />

  const semAvaliacoes = erro instanceof ApiError && erro.status === 422

  function pedir() {
    return executar(async () => {
      const resposta = await pedirRecomendacoes()
      setIndicacoes(resposta.recomendacoes)
    })
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold">Para você</h1>
          <p className="mt-1 max-w-prose text-sm text-muted">
            A IA analisa as suas notas e comentários e indica jogos da loja parecidos com os que você gostou, evitando
            os parecidos com os que não gostou.
          </p>
        </div>
        <Button onClick={pedir} disabled={enviando}>
          {enviando ? 'Analisando suas avaliações...' : indicacoes ? 'Pedir novamente' : 'Pedir indicações'}
        </Button>
      </div>

      {erro && (
        <Alert tone={semAvaliacoes ? 'info' : 'error'}>
          {erro.message}
          {semAvaliacoes && (
            <>
              {'. '}
              <Link to="/" className="font-semibold underline">
                Ir ao catálogo
              </Link>
            </>
          )}
        </Alert>
      )}

      {enviando ? (
        <div className={GRADE} aria-busy="true" aria-label="Gerando indicações">
          {Array.from({ length: 4 }, (_, i) => (
            <GameCardSkeleton key={i} />
          ))}
        </div>
      ) : indicacoes && indicacoes.length === 0 ? (
        <p className="rounded-2xl border border-dashed border-line p-10 text-center text-sm text-muted">
          Nenhum jogo para indicar agora. Avalie outros jogos ou volte quando o catálogo tiver novidades.
        </p>
      ) : (
        indicacoes && (
          <ul className={GRADE}>
            {indicacoes.map(({ jogo, justificativa }) => (
              <li key={jogo.id} className="flex flex-col gap-2">
                <GameCard jogo={jogo} />
                {justificativa && <p className="text-sm leading-relaxed text-muted">{justificativa}</p>}
              </li>
            ))}
          </ul>
        )
      )}
    </div>
  )
}
