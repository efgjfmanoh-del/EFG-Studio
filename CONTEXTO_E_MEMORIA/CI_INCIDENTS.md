# CI recovery — 2026-11-27
Run 46059856880 / job 140711205924 / SHA da4fd76f10200f03abb1912e130b88bf3ed96f64
Falha determinística de ambiente: sdkmanager: command not found, exit 127, antes dos testes; APK skipped. Correção: runner Ubuntu 24.04 explícito, setup-android nos dois jobs, descoberta explícita de sdkmanager e verificação de plataforma/build-tools antes de Gradle. Novo SHA exige regressão completa. Sem retry cego. Resultado da nova execução e validação física pendentes. Recuperação automática de falhas arbitrárias não instalada.

Run 46060021279 / job 140711742663 / SHA 094c50395b50555195c12aa2dfd8fbc7d6b771ca: setup-android encontrou sdkmanager 16.0, mas tentou instalar o pacote legado 'tools', inexistente. Falha determinística exit 1. Removida a action; script compartilhado verifica SDK 35 preinstalado e somente se necessário chama sdkmanager por caminho absoluto para os dois pacotes requeridos. Novo SHA; regressão completa pendente.


## Lab v122 — 2026-12-01 UTC
Run 46556625058 / job 142333221563 / SHA 94f1ce8d49f6b15efcb7f4ba87078383ed08bf3e: 241 testes executados, 1 falhou (StudioLayoutTest.fullSurfaceCoordinatesMatchRulerAndLane, linha 34). DSP nativo aprovado, APK e assinatura skipped. Causa determinística: teste de clamp mantinha 599999 ms como máximo após ampliação autorizada a 3600000 ms. Correção: verificar travessia do limite antigo com resultado 605858, clamp no novo limite e seek no fim; ampliar cobertura de coordenadas a 45 e 60 min. Sem remoção do gate, sem alteração do motor nesta correção, mesma versionCode 122 (release ainda não publicada). Novo SHA e regressão integral; não reexecutar cegamente SHA falho. Validação física pendente.
