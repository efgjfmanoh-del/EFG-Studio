# CI recovery — 2026-11-27
Run 46059856880 / job 140711205924 / SHA da4fd76f10200f03abb1912e130b88bf3ed96f64
Falha determinística de ambiente: sdkmanager: command not found, exit 127, antes dos testes; APK skipped. Correção: runner Ubuntu 24.04 explícito, setup-android nos dois jobs, descoberta explícita de sdkmanager e verificação de plataforma/build-tools antes de Gradle. Novo SHA exige regressão completa. Sem retry cego. Resultado da nova execução e validação física pendentes. Recuperação automática de falhas arbitrárias não instalada.

Run 46060021279 / job 140711742663 / SHA 094c50395b50555195c12aa2dfd8fbc7d6b771ca: setup-android encontrou sdkmanager 16.0, mas tentou instalar o pacote legado 'tools', inexistente. Falha determinística exit 1. Removida a action; script compartilhado verifica SDK 35 preinstalado e somente se necessário chama sdkmanager por caminho absoluto para os dois pacotes requeridos. Novo SHA; regressão completa pendente.
