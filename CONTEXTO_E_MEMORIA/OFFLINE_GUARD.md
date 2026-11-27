# EFG Offline Guard — requisito obrigatório
27/11/2026: todas as funções do estúdio offline. Única exceção autorizada: atualizações opcionais dentro do app, modelo Colheita Vitural.
- Sem login, servidor de áudio, publicidade, telemetria, validação remota de licença. Nenhum upload de gravações, projetos ou configurações.
- Gravação, edição, efeitos, EFG Tune, mix, master, exportação e backups no dispositivo; recursos empacotados.
- INTERNET e REQUEST_INSTALL_PACKAGES somente para UpdateCenter, canal QA próprio via HTTPS GitHub. Nenhuma outra permissão de rede. Auditoria estática e manifesto do APK em CI; não equivale a isolamento de rede por processo.
- DownloadManager continua em segundo plano e pode retomar pausas conforme Android/servidor. Verificação SHA-256, tamanho, pacote, versão, assinatura igual à instalação e manifesto. Android exige confirmação para instalar.
- Atualização opcional, nunca bloqueia uso offline. Testes físicos em modo avião e interrupção de download, migração e instalação pendentes.
- Chave permanente exclusiva EFG Studio em secrets, certificado público fixado no gate no repositório. Não copiar chave Colheita/LyricLab. Builds debug anteriores não garantem compatibilidade. Não desinstalar sem preservar dados.
- Publicação QA somente via workflow_dispatch publish_qa=true ou commit explicitamente autorizado com prefixo qa-authorized: e assinatura configurada. Sem publicação oficial automática.