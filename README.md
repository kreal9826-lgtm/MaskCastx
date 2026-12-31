# MaskCast, Fase 4

Descoberta, pareamento por QR code e teste de conexão assinado. Ainda não espelha a tela.

## Atualizar o repositório pelo Termux
    unzip -o ~/storage/shared/Download/maskcast.zip -d ~
    cd ~/maskcast
    git add -A && git commit -m "Fase 4" && git push

Sem repositório ainda: `git init -b main`, `git add -A`, `git commit -m "Fase 4"` e
`gh repo create maskcast --private --source=. --push`.

## Baixar os APKs
    gh run watch
    gh run download -n maskcast-apks -D ~/storage/downloads/maskcast

Desinstale os APKs anteriores antes de instalar (a assinatura de teste muda).
Se a compilação falhar: `gh run view --log-failed`.

## Testar (app único, nos dois aparelhos)
1. Inicie o servidor (`python run.py`) e informe o endereço nos dois aparelhos.
2. Em B, toque em RECEBER e gere o QR code.
3. Em A, toque em TRANSMITIR, leia o QR code e toque em "Testar conexão".
4. Em B, aceite. Saia de RECEBER: B deve sumir da lista de A.
5. Inverta: A em RECEBER e B em TRANSMITIR (sem parear de novo).
