<div align="center">

# TeleClone Homunculus Edition (Versão V7)

**Clonador nativo e resiliente de canais, fóruns e grupos do Telegram para Android com transferência nuvem-a-nuvem via TDLib (MTProto) e interface temática Homunculus.**

[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.22-141418?logo=kotlin&logoColor=E5252A)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-141418?logo=jetpackcompose&logoColor=E5252A)](https://developer.android.com/jetpack/compose)
[![TDLib / MTProto](https://img.shields.io/badge/TDLib%20%2F%20MTProto-1.8.56-141418?logo=telegram&logoColor=2ECC71)](https://core.telegram.org/tdlib)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-141418?logo=android&logoColor=2ECC71)](https://developer.android.com)
[![Build & Release](https://github.com/hyenorthh-oss/TeleClone-Homunculus/actions/workflows/build.yml/badge.svg)](https://github.com/hyenorthh-oss/TeleClone-Homunculus/actions/workflows/build.yml)

[**Baixar APK Homunculus V7 (Releases)**](https://github.com/hyenorthh-oss/TeleClone-Homunculus/releases/latest) · [**Código-Fonte**](https://github.com/hyenorthh-oss/TeleClone-Homunculus) · [**Licença MIT**](LICENSE)

</div>

---

## Visão Geral e Recursos da Versão V7

O **TeleClone Homunculus Edition** (`com.teleclone.app.homunculus`) é um cliente Telegram Android nativo de alta performance projetado para sincronização e replicação resiliente entre canais, supergrupos e fóruns com separação de tópicos, proteção ativa anti-ban e identidade visual temática alquímica inspirada no mangá *Homunculus*.

### ⚡ Engenharia e Funcionalidades Principais

- **Instalação Lado a Lado Independente:** ApplicationId exclusivo `com.teleclone.app.homunculus`, permitindo uso simultâneo com o TeleClone padrão ou clientes oficiais do Telegram sem conflito de sessão.
- **Clonagem Nuvem-a-Nuvem (`sendCopy`):** Utiliza `TdApi.ForwardMessages` com `sendCopy = true` diretamente pela infraestrutura de servidores do Telegram — sem assinatura de reencaminhamento e sem tráfego de dados no aparelho.
- **Fallback para Conteúdo Protegido (`CHAT_FORWARDS_RESTRICTED`):** Canais que bloqueiam encaminhamentos diretos contam com rotina assíncrona automática (`ProtectedContentReuploader`) que faz download em memória/cache local via TDLib e reenvio transparente com limpeza garantida dos arquivos temporários.
- **Modo Lote Avançado (`BatchMode`) & Anti-Ban Jitter:** Agrupamento de mensagens em blocos configuráveis com intervalo aleatório (*Jitter*) entre envios para mitigação de restrições por limitação de taxa (`FLOOD_WAIT`).
- **Leitura Antecipada (`Prefetch IO`):** Otimização que pré-carrega e valida o lote seguinte em paralelo no `Dispatchers.IO` enquanto a contagem de atraso é executada, eliminando pausas na interface.
- **Motor Paginado Anti-Travamento & Checkpoints:** Processamento em streaming por lotes pequenos (50 a 100 mensagens via `fromMessageId`), liberando a RAM após cada lote e salvando checkpoint local por `(sourceChatId, targetChatId, topicId)` para retomada exata.
- **Clonagem por Tópico Específico (Fóruns):** Detecção automática de chats fórum (`isForum`), seleção de tópico específico via `GetForumTopicHistory` e escolha de destino (espelhar tópicos, chat geral ou tópico específico).
- **Interface Otimizada a 60 FPS:** `LazyColumn`/`LazyRow` virtualizadas com `key` e `contentType`, estados `@Immutable`, `derivedStateOf` e throttling de progresso.
- **Indexador com Códigos Curtos (#abc123) & Resumo Fixado:** Geração determinística de códigos curtos de auditoria para cada bloco/tópico e fixação de mensagem-índice navegável no destino.
- **Segundo Plano Resiliente com WakeLock:** Serviço contínuo em primeiro plano (`CloneForegroundService`) com `PARTIAL_WAKE_LOCK`, notificação persistente com controles rápidos de pausa/retomada e compatibilidade plena com Android 14 (API 34).
- **Dupla Estética Homunculus:**
  - **Homunculus Dark (Padrão):** Fundo preto absoluto AMOLED (`#050505`), cartões em grafite profundo (`#0E0E10`) e detalhes em ouro pálido.
  - **Homunculus Lilás:** Fundo temático lilás alquímico (`#EEE4F5`), cartões lavanda suave e detalhes em roxo profundo (`#623C7E`).
  - **Manga Backdrop Dinâmico:** Fundo ilustrado sutil com crossfade suave a cada 14 segundos.
- **Relatórios em Formato `.txt`:** Exportação direta de auditorias completas de clonagem na pasta Downloads do aparelho.

---

## Como Baixar e Instalar

1. Acesse a aba de **Releases** do projeto:  
   👉 **[https://github.com/hyenorthh-oss/TeleClone-Homunculus/releases/latest](https://github.com/hyenorthh-oss/TeleClone-Homunculus/releases/latest)**
2. Em **Assets**, baixe o instalador **`TeleClone-Homunculus.apk`** da versão **V7**.
3. Abra o arquivo baixado para instalar no seu aparelho Android (**Android 8.0 Oreo até Android 14 / API 34+**).

> [!NOTE]
> **Permissões do Android:** Por ser um aplicativo independente distribuído via GitHub (open-source), o sistema pode solicitar autorização para *"Instalar apps de fontes desconhecidas"*. Conceda a autorização normalmente. Caso o *Google Play Protect* apresente um aviso de aplicativo não catalogado na Play Store, selecione *"Mais detalhes"* e em seguida *"Instalar assim mesmo"*. Todo o código-fonte e o pipeline de compilação pública no GitHub Actions estão disponíveis para auditoria.

---

## Configuração Inicial (`API_ID` e `API_HASH`)

Para conectar sua conta diretamente aos servidores do Telegram via protocolo oficial MTProto:

1. Acesse **[https://my.telegram.org](https://my.telegram.org)** no navegador do celular ou computador e entre com seu número de telefone.
2. Acesse a seção **API development tools**.
3. Cadastre uma aplicação rápida (ex: título e nome curto `TeleClone`) e salve.
4. Copie o **`App api_id`** (número) e o **`App api_hash`** (chave alfanumérica).
5. Abra o **TeleClone Homunculus**, insira os dados de API, digite seu telefone em formato internacional (ex.: `+5511999999999`), informe o código recebido no aplicativo oficial do Telegram e sua senha de verificação em duas etapas (2FA), se houver.

> [!IMPORTANT]
> **Segurança Local:** Todas as credenciais, chaves criptográficas de sessão TDLib e preferências do usuário ficam armazenadas exclusivamente no armazenamento seguro do seu dispositivo via Jetpack DataStore e Room Database. Nenhuma informação trafega por servidores de terceiros.

---

## Compilação a partir do Código-Fonte

Pré-requisitos: JDK 17 e Android SDK 34 configurados.

```bash
git clone https://github.com/hyenorthh-oss/TeleClone-Homunculus.git
cd TeleClone-Homunculus
chmod +x gradlew
./gradlew assembleDebug
```

O arquivo gerado estará em:
```
app/build/outputs/apk/debug/app-debug.apk
```

---

## Licença

Distribuído sob a licença **MIT**. Consulte o arquivo [LICENSE](LICENSE) para maiores detalhes.
