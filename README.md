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

## Testar
1. No celular: `cd ~/maskcast/backend && pip install -r requirements.txt && termux-wake-lock && python run.py`.
2. Abra o app na TV, confira o endereço e gere o QR code.
3. No app do celular, leia o QR code e toque em "Testar conexão".
