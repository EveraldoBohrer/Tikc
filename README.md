# TikControl Auto — protótipo 0.1

Aplicativo Android experimental em Kotlin para Fiat Toro 2026 e Motorola Edge 60 Pro (Android 17). Objetivo futuro: avançar/voltar vídeos do TikTok com os botões de mídia do volante, mantendo o vídeo no celular e o áudio no carro, sem root nem alteração da central.

## Estado real
- Estrutura inicial do aplicativo e serviço de acessibilidade implementados.
- **Ainda não existe integração funcional com os botões do volante ou Android Auto.** Não há garantia de que comandos de mídia sejam entregues a um aplicativo externo.
- O protótipo **não foi compilado nem testado em aparelho**.
- Os botões de teste na tela disparam gesto somente quando o TikTok está em primeiro plano; ao retornar ao TikTok, a tela de teste perde foco, portanto é necessário implementar um acionador seguro para testes práticos.
- Acessibilidade exige habilitação manual nas configurações do Android.

## Próximas etapas
1. Compilar com Android Studio e corrigir eventuais incompatibilidades do Android 17.
2. Criar diagnóstico de MediaSession para descobrir se os comandos do volante chegam ao aplicativo (com carro estacionado).
3. Só depois conectar eventos comprovadamente recebidos aos gestos de acessibilidade.

**Segurança:** não manipular vídeos ou telefone durante a condução. Não exibir vídeo na central do veículo.
