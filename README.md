# GestBov 2

App Android de gestão de rebanho bovino, com as telas redesenhadas ("Caderneta de curral").

- Começou como cópia do GestBovMobile, branch `feat/campo-1.2` (commit `9e36642`). O projeto antigo não é alterado.
- Usa o mesmo backend de produção (https://trackbov-backend.onrender.com) e o mesmo login.
- `applicationId` é `br.com.alura.gestbov.app`: instala junto com o app antigo, com dados próprios no celular.
- O pacote do código continua `br.com.alura.gestbov`.

## Desenhos

Canvas com os desenhos aprovados: Etapa 1 (direção) e Etapa 2 (todas as telas e guia do sistema).

## Decisões de fluxo

- Mantidos como no app antigo: "Confirmar pesagem" a cada animal e "Finalizar e salvar" no fim da pesagem.
- Novo: no cadastro, estágio e protocolo repetem os do animal anterior; brinco sugerido = maior número da base + 1; idade padrão 12 meses.
- Tela de login: igual à do app antigo.
