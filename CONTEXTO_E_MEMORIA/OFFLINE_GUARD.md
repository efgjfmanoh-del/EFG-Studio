# EFG Offline Guard — requisito obrigatório
Aprovado pelo criador em 27/11/2026: EFG Studio totalmente offline.
- Sem login, conta, servidor, anúncios, telemetria, assinatura online ou validação de licença pela internet.
- Gravação, importação de arquivos locais, sessões, timeline, edição, mixagem, roteamento, sidechain, EFG Tune, plugins, masterização, presets, exportação e backups: processamento e armazenamento no dispositivo.
- Bibliotecas, modelos e recursos necessários devem acompanhar o APK; nenhuma instalação/download de conteúdo necessário após a instalação.
- APK principal não deve declarar INTERNET, ACCESS_NETWORK_STATE, CHANGE_NETWORK_STATE, ACCESS_WIFI_STATE ou CHANGE_WIFI_STATE. CI verifica permissões do APK final e impede artefato de entrega se política falhar.
- GitHub Actions e distribuição do APK são externos ao aplicativo. Atualização pela internet não faz parte das funções offline; até decisão específica sobre atualizador opcional, instalar versões manualmente mantendo assinatura compatível. Não adicionar acesso de rede ao APK por padrão.
- Testes de aceitação em aparelho: modo avião (Wi-Fi e dados desligados), iniciar a frio, importar arquivo local, gravar, reabrir sessão, aplicar efeitos, reproduzir e exportar WAV. Repetir para cada funcionalidade futura.
- A ausência de permissão de rede não comprova sozinha o funcionamento físico de todas as ferramentas. Não declarar EFG Tune ou demais funcionalidades futuras implementadas.
