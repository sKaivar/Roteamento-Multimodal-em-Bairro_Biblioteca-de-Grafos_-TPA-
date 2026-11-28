# Roteamento Multimodal Intrabairro — Biblioteca de Grafos (Técnicas de Programação Avançada)

Alunos: Kaiva Gums, Caio Rangel, João Victor Araujo

Dado um bairro modelado como malha viária (recorte de Jardim Camburi, Vitória/ES) e dois locais *P* e *Q*,
o sistema calcula a rota de menor tempo em três modalidades — **a pé**, **a pé + ônibus** e **bicicleta** —,
informa se cada uma respeita o limite de tempo, decompõe o tempo por meio de transporte e imprime um guia
passo a passo. As modalidades viáveis são listadas em ordem crescente de tempo.

## Como compilar e executar

Na raiz do repositório (a pasta que contém `src/` e `dados/`), com Java 14 ou superior:

```bash
javac -encoding UTF-8 -d bin $(find src -name "*.java")
java -cp bin apresentacao.Main dados/bairro.txt
```

O argumento é opcional; sem ele, o programa lê `dados/bairro.txt`.

## Estrutura

| Pacote | Conteúdo |
| --- | --- |
| `estruturas` | Lista encadeada, fila e heap mínimo próprios (nenhuma coleção do Java) |
| `grafo` | Biblioteca genérica: `Vertice<T>`, `Aresta<T>`, `Grafo<T>` (lista de adjacências), busca em largura e Dijkstra |
| `dominio` | `Local`, `Trecho`, `LinhaOnibus`, `TrechoOnibus`, `Mapa` e enumerações |
| `persistencia` | `RepositorioMapaArquivo`: leitura do arquivo do bairro |
| `servico` | `ModeloCusto` (metros → minutos), `ConstrutorGrafos` (quatro grafos), `ServicoRotas`, `ServicoMapa` |
| `apresentacao` | `MenuConsole` e `Main` |

## Modelo

- Peso de toda aresta = **tempo em minutos**; a distância (m) é atributo do arquivo.
- Velocidades: a pé 5 km/h, bicicleta 15 km/h, ônibus 20 km/h (configuráveis em `ModeloCusto`).
- Ciclovia: tempo de bicicleta × 1/2; ciclovias são bidirecionais, ruas de mão única não.
- Espera fixa de **8 min a cada embarque**, inclusive em baldeação.
- Grafos: pedestre (não dirigido), ciclista (dirigido), ônibus (dirigido, um vértice por par
  *parada@linha*) e composto em camadas para a modalidade II (embarque = 8 min, desembarque = 0).

## Arquivo de dados

`dados/bairro.txt` foi gerado a partir do OpenStreetMap (© colaboradores do OSM, licença ODbL) por
`ferramentas/osm_para_bairro.py`. Seções: `[VERTICES]`, `[TRECHOS]`, `[LINHAS]`, `[TRECHOS_ONIBUS]`;
campos separados por `;`, linhas com `#` são comentários. O formato completo está no cabeçalho do arquivo.

Tamanhos atuais: 443 locais, 620 trechos, 42 linhas-sentido → grafos pedestre 443/598,
ciclista 443/667, ônibus 297/252, composto 740/2042 (vértices/arestas).
