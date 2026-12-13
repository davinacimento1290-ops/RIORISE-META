# RIORISE

Aplicativo Android nativo para acompanhar metas financeiras.

## Regra RIORISE
- Cada R$ 4.000,00 acumulados completam 1 dia.
- Depósitos parciais são somados automaticamente.
- Um único lançamento pode completar vários dias.
- A meta inicial é de 90 dias.
- O contador continua sem limite depois do dia 90.
- O saldo restante passa para o próximo dia.

## Tecnologia
- Kotlin e Android nativo
- Jetpack Compose + Material 3
- Persistência local no aparelho
- Testes unitários JUnit
- GitHub Actions para testes e geração dos APKs

## Dados
Os lançamentos são guardados localmente no dispositivo. Esta versão não envia dados financeiros para servidores.

## Build
O workflow **Android CI** executa os testes e, quando os quatro secrets de assinatura estão configurados no GitHub, gera e publica o APK release assinado. Sem os secrets, publica somente o APK de debug.
