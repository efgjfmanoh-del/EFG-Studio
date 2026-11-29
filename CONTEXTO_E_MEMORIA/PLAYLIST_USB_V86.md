# Lab v86
- Vídeo 1000609214: arraste na área preta muda relógio (6.817 / 25.091 / 17.673 / 7.071 s). ScrubLayer compartilhava seek no arraste de fundo. Corrigido para navegação independente, com follow desligado durante pan e retorno pelo botão Seguir. Toque deliberado e edição de clipe selecionado mantidos.
- Menu de pistas restrito a vocal, áudio existente e pista livre; presets antigos e identidade de saves preservados. Importar instrumental continua permitido.
- Usuário relatou latência muito melhor, captura abafada e chiado USB intermitente. No Android Standard, desativação best-effort de AGC/NS/AEC controláveis por sessão USB, liberação no finally. Não muda buffer, sample rate, compensação, backend nem WAV original. Oboe inalterado. Sem evidência de causa física do chiado; testar interface, fonte, clipping, xruns e ouvir WAV seco. Não declarar resolvido sem teste físico.
- Regressão matemática e contrato de navegação, build e assinatura Lab. Produção preservada.
