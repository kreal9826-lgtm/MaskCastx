# Protocolo MaskCast v1

Autenticação HTTP: `Authorization: Bearer <token>`.

| Rota | Quem | Corpo | Resposta |
| --- | --- | --- | --- |
| GET /health | qualquer | | status, protocol |
| POST /devices | qualquer | name, role (sender ou receiver) | id, token |
| GET /devices | autenticado | | dispositivos pareados e online |
| POST /pairings/invites | TV | | code, expiresIn (120 s) |
| POST /pairings | celular | code | receiverId |
| DELETE /pairings/{id} | participante | | 204, desfaz o par |
| GET /pairings/claim | TV | | senderId que usou o convite |
| POST /sessions | celular | receiverId | id |
| DELETE /sessions/{id} | participante | | 204 |

## WebSocket /ws
1. Enviar `{"type":"auth","token":"..."}` em até 10 s e receber `ready`.
2. A TV recebe `session` (sessionId, senderId).
3. Os dois trocam `offer`, `answer`, `candidate` e `bye` com sessionId, payload e mac.

O servidor repassa payload e mac sem interpretar. Os apps calculam `mac` como HMAC-SHA256 (hexadecimal)
de `type\nsessionId\npayload`, com o segredo do QR code, e recusam mensagens com mac inválido.

Na Fase 4, `offer` e `answer` carregam um desafio aleatório para testar a conexão. Na Fase 6 passam a carregar o SDP.

## Papéis e aceite
Um único app: o papel é escolhido a cada uso (`role` em /devices é opcional).
Quem está em RECEBER envia `{"type":"available","payload":"true"}`; só então POST /sessions é aceito (senão 409).
O destinatário envia `accept` (assinado) antes de qualquer `offer`, `answer` ou `candidate`; para recusar, encerra a sessão.
