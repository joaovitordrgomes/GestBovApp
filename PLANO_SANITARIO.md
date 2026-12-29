# Plano sanitário: proposta para a parte do animal

Versão 2, em cima do que já está na `main` (migration 049): o **protocolo com etapas é o plano**. Não precisa de
`/planos-sanitarios`. Um animal pode ter **vários protocolos** ao mesmo tempo.

Por enquanto entra só vacina, vermífugo e medicamento. **Dieta fica de fora** (decidido em 29/12/2026).

Continua como está: `GET /protocolos` com `etapas`, `itens` só da 1ª etapa, `POST /protocolos` com `nome` e `itens`.

## O que falta para o app funcionar

| Rota | Para quê | Corpo |
|---|---|---|
| `GET /animais/{id}/protocolos` | protocolos e etapas do animal, com as próximas datas | |
| `POST /animais/{id}/protocolos` | pôr em mais um protocolo, sem aplicar nada | `protocolo_id`, `data_inicio` (padrão hoje) |
| `DELETE /animais/{id}/protocolos/{vinculo_id}` | tirar de um protocolo; o que já foi aplicado fica | |
| `POST /animais/{id}/etapas/{etapa_id}/aplicar` | aplicar todos os itens da etapa e concluí-la | `data`, `itens` (opcional: `item_id` e `dose`, para mudar a dose na hora) |
| `PATCH /animais/{id}/etapas/{etapa_id}` | ajustar só neste animal | `motivo` + `proxima_data`, `repetir_dias`, `itens`, `situacao` |
| `POST /animais/{id}/etapas` | tratamento só deste animal (doença, bicheira) | `nome`, `motivo`, `proxima_data`, `itens`, `repetir_dias`, `repeticoes` |
| `POST /animais/{id}/aplicacoes` | aplicação avulsa que conta como a etapa | campo novo opcional `etapa_id` |

`etapa_id` aqui é a etapa **do animal** (a cópia dele), não a do protocolo. `aplicar` com `Idempotency-Key`, como já
existe no protocolo e no lote.

## Resposta de `GET /animais/{id}/protocolos`

```json
{
  "protocolos": [
    { "id": "uuid-vinculo", "protocolo_id": "uuid-p", "nome": "Entrada", "data_inicio": "2026-12-28" }
  ],
  "etapas": [
    { "id": "uuid-etapa-do-animal", "vinculo_id": "uuid-vinculo", "protocolo_nome": "Entrada",
      "nome": "Reforço", "situacao": "ativa", "proxima_data": "2027-01-18", "tolerancia_dias": 3,
      "gatilho": "apos_etapa", "estagio": null, "repetir_dias": null, "repeticoes": null, "feitas": 0,
      "ajustada": false, "observacao": null,
      "itens": [ { "item_id": "uuid-i", "item_nome": "Vacina Y", "unidade_aplicacao": "ml", "dose": 2.0 } ] }
  ]
}
```

- `vinculo_id` nulo = tratamento só deste animal.
- `situacao`: `ativa`, `pausada`, `concluida` ou `cancelada`.
- `proxima_data` nula = ainda sem data (etapa manual, esperando a etapa-base, ou o animal não chegou ao estágio).

## Regras

1. **Cópia por animal:** ajustar uma etapa não muda o protocolo nem os outros animais.
2. **Cadastro com `protocolo_id`:** continua aplicando a 1ª etapa, e passa a ligar o animal ao protocolo com essa etapa já
   concluída. Sem isso, o app pediria no mesmo dia uma dose que o animal já tomou.
3. **Próxima data** conta do dia em que foi aplicado, não do dia previsto.
4. **Mesmo produto em dois protocolos:** a aplicação só conclui a etapa indicada em `etapa_id`. As outras não mudam.
5. **Aplicação sem `etapa_id`** não mexe em nenhuma data.
6. **Aplicação excluída:** a etapa volta a ficar por fazer.
7. **Peão (`operador`):** precisa poder ler e aplicar etapa. Hoje a base recusa aplicação dele. Ajustar, vincular e incluir
   tratamento continuam sem ele.

## Pontos que o modelo de hoje não cobre

- **Tarefa sem produto** (ex.: avaliar casco): etapa sem itens é recusada.
- **Fim da repetição:** `repetir_dias` não tem limite. Falta um `repeticoes` (ex.: 3 doses), principalmente no tratamento.
