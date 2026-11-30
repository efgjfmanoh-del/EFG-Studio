# Lab v102 — organização da playlist, Mixer e FX
Base v101 0e3b631, run 46370224010 (test/native-dsp aprovados, APK em execução na auditoria). Referência funcional: pesquisa anterior e comportamento observável de DAWs móveis; código original EFG.
- Playlist: atalhos de canal atribuído (abre mix/roteamento da pista) e FX da pista visíveis, nomes maiores; mantém medidores, M/S, pan, área fixa, ondas reais, gestos, seleção. Sem criação automática de pistas.
- Mixer: seleção independente da abertura dos plugins; seletor de canais com salto de rolagem, identificação de pistas diretas e acesso à cadeia FX. Master fixo. Sem alterar grafo, sidechain, PDC, ganho ou dados.
- Retrato: FX em faixa horizontal inferior recolhível em vez de painel lateral estreito; paisagem ampla mantém painel lateral. Slots horizontais legíveis, preservando reorder/ativação/mix/presets. Tune viewport próprio com rolagem sem reduzir escala de texto e alvos de toque, transporte fixo.
- Decisões UX próprias; sem captura física, regressão integral e validação visual em retrato/paisagem pendentes. Main v60 preservada; sync Dev Center não confirmado.
