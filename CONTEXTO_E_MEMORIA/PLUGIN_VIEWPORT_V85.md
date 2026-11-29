# Lab v85 — lote integrado
Base: v84 (12 variantes) e commit db80f77 (mix do slot independente).
- Viewport nativa sem rolagem vertical, knobs menores, escala de ajuste para telas limitadas, cor por família; popup EQ arredondado, translúcido e mais estreito.
- Biblioteca mostra contagem correta e identifica EQs analógicos em Equalizadores.
- Trava opcional contra busca acidental no transporte flutuante; reprodução continua. O significado de "travar tempo" não estava especificado além da frase; não altera BPM, não implementa loop.
- Mix do slot separado de mix/correção internos, dry do Tune alinhado à latência, preservação de presets e saves. Testes unitários incluídos no commit anterior.
- UI ainda requer captura real e validação de tamanho de toque, especialmente landscape; identidade visual parcial, não reprodução integral dos mockups. Sem oversampling novo.
- Canal Lab, produção preservada.