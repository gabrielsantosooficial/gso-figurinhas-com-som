#!/usr/bin/env bash
# Restaura os arquivos binarios codificados em .b64 (png/webp/opus/wav/jar).
# Eles foram codificados porque o envio para o GitHub foi feito em texto.
# Nunca edite um .b64 na mao. Para trocar um binario, substitua o arquivo
# restaurado e gere o .b64 de novo: base64 -w 76 arquivo > arquivo.b64
set -euo pipefail
cd "$(dirname "$0")/.."
count=0
while IFS= read -r -d '' f; do
  base64 -d "$f" > "${f%.b64}"
  rm "$f"
  count=$((count+1))
done < <(find . -name '*.b64' -print0)
echo "Binarios restaurados: $count"
if [ -f BINARIOS-SHA256.txt ]; then
  grep -E '^[0-9a-f]{64}  ' BINARIOS-SHA256.txt | sha256sum -c - --quiet && echo "SHA-256 conferido: todos os binarios byte a byte iguais aos originais."
fi
