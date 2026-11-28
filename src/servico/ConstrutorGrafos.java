package servico;

import dominio.ILinhaOnibus;
import dominio.ILocal;
import dominio.IMapa;
import dominio.ITrecho;
import dominio.ITrechoOnibus;
import dominio.Local;
import dominio.SentidoBicicleta;
import dominio.TipoLocal;
import estruturas.ILista;
import grafo.Grafo;
import grafo.IAresta;
import grafo.IGrafo;
import grafo.Vertice;

/**
 * Converte o {@link IMapa} (distâncias em metros e atributos dos trechos) nos quatro grafos
 * do sistema, todos ponderados por TEMPO, em minutos. Todo peso passa pelo {@link IModeloCusto}.
 *
 * <ul>
 *   <li><b>Pedestre</b> — não dirigido; uma aresta por trecho caminhável.</li>
 *   <li><b>Ciclista</b> — dirigido; ruas de mão única geram um arco, ruas de mão dupla e
 *       ciclovias geram dois (ciclovias são sempre bidirecionais).</li>
 *   <li><b>Ônibus</b> — dirigido; um vértice por par (parada, linha), com id
 *       {@code "P0004@0160-1"}, e um arco por trecho entre paradas consecutivas.</li>
 *   <li><b>Composto</b> — dirigido, em duas camadas: A (pedestre) e B (ônibus), ligadas por
 *       arcos de embarque (A→B, peso = espera) e de desembarque (B→A, peso = 0). Como cada
 *       linha tem vértices próprios, a baldeação cobra nova espera: desembarque + embarque.</li>
 * </ul>
 *
 * <p><b>Convenção de rótulos</b> (lida pelo {@code ServicoRotas} para montar o guia):
 * caminhada e bicicleta = nome da via; ônibus e embarque = código da linha;
 * desembarque = {@value #ROTULO_DESEMBARQUE}.
 *
 * <p><b>Complexidade.</b> Cada {@code adicionarAresta} do {@link Grafo} localiza os dois
 * vértices por busca sequencial, O(V); construir um grafo custa, portanto, O(V·E).
 * Para este bairro (V ≤ 740, E ≤ 2042), isso equivale a poucos milhões de comparações.
 */
public class ConstrutorGrafos implements IConstrutorGrafos {

    /** Separador entre o id da parada física e o código da linha nos vértices da camada B. */
    public static final String SEPARADOR_LINHA = "@";

    /** Rótulo das arestas de desembarque (B→A). */
    public static final String ROTULO_DESEMBARQUE = "desembarque";

    private final IModeloCusto modeloCusto;

    /**
     * @param modeloCusto regras de conversão de metros em minutos
     * @throws IllegalArgumentException se o modelo for nulo
     */
    public ConstrutorGrafos(IModeloCusto modeloCusto) {
        if (modeloCusto == null) {
            throw new IllegalArgumentException("O modelo de custo não pode ser nulo.");
        }
        this.modeloCusto = modeloCusto;
    }

    // ================================================================ pedestre

    /**
     * Grafo NÃO dirigido: todos os locais como vértices; cada trecho com pe = S vira uma
     * aresta de peso {@code tempoCaminhada}, rotulada com o nome da via.
     */
    @Override
    public IGrafo<ILocal> construirPedestre(IMapa mapa) {
        exigirMapa(mapa);
        IGrafo<ILocal> grafo = new Grafo<>(false);
        adicionarTodosOsLocais(grafo, mapa);

        for (ITrecho t : mapa.getTrechos()) {
            if (t.permitePedestre()) {
                float minutos = modeloCusto.tempoCaminhada(t.getDistanciaMetros());
                grafo.adicionarAresta(t.getOrigem(), t.getDestino(), minutos, t.getNomeVia());
            }
        }
        return grafo;
    }

    // ================================================================ ciclista

    /**
     * Grafo DIRIGIDO: todos os locais como vértices. Para cada trecho pedalável, cria o arco
     * origem→destino; se for de mão dupla (AMBOS) ou ciclovia, cria também destino→origem.
     * Peso = {@code tempoBicicleta(distância, ciclovia)}, já com o fator 1/2 da ciclovia.
     */
    @Override
    public IGrafo<ILocal> construirCiclista(IMapa mapa) {
        exigirMapa(mapa);
        IGrafo<ILocal> grafo = new Grafo<>(true);
        adicionarTodosOsLocais(grafo, mapa);

        for (ITrecho t : mapa.getTrechos()) {
            SentidoBicicleta sentido = t.getSentidoBicicleta();
            if (sentido == null || sentido == SentidoBicicleta.NENHUM) {
                continue;   // escadaria, calçada, travessia: não pedalável
            }
            float minutos = modeloCusto.tempoBicicleta(t.getDistanciaMetros(), t.temCiclovia());
            grafo.adicionarAresta(t.getOrigem(), t.getDestino(), minutos, t.getNomeVia());

            if (sentido == SentidoBicicleta.AMBOS || t.temCiclovia()) {
                grafo.adicionarAresta(t.getDestino(), t.getOrigem(), minutos, t.getNomeVia());
            }
        }
        return grafo;
    }

    // ================================================================ ônibus

    /**
     * Grafo DIRIGIDO de ônibus: para cada linha e cada trecho dela, obtém (ou cria) os
     * vértices "parada@linha" das duas pontas e acrescenta o arco com peso
     * {@code tempoOnibus}, rotulado com o código da linha.
     */
    @Override
    public IGrafo<ILocal> construirOnibus(IMapa mapa) {
        exigirMapa(mapa);
        IGrafo<ILocal> grafo = new Grafo<>(true);

        for (ILinhaOnibus linha : mapa.getLinhas()) {
            String codigo = linha.getCodigo();
            for (ITrechoOnibus t : linha.getTrechos()) {
                ILocal origem = obterOuCriarParadaLinha(grafo, t.getOrigem(), codigo);
                ILocal destino = obterOuCriarParadaLinha(grafo, t.getDestino(), codigo);
                float minutos = modeloCusto.tempoOnibus(t.getDistanciaMetros());
                grafo.adicionarAresta(origem, destino, minutos, codigo);
            }
        }
        return grafo;
    }

    // ================================================================ composto

    /**
     * Grafo composto em camadas (modalidade II), DIRIGIDO:
     * <ol>
     *   <li>vértices do pedestre (camada A) e do ônibus (camada B);</li>
     *   <li>arcos do pedestre — a lista de adjacências de um grafo não dirigido já traz os
     *       dois sentidos, então cada arco é copiado uma única vez;</li>
     *   <li>arcos do ônibus;</li>
     *   <li>para cada vértice "parada@linha": embarque (parada física → parada@linha,
     *       peso = espera, rótulo = código da linha) e desembarque (parada@linha → parada
     *       física, peso 0).</li>
     * </ol>
     * Um único Dijkstra sobre este grafo resolve a modalidade II, inclusive com baldeações.
     *
     * @param pedestre grafo pedestre já construído
     * @param onibus   grafo de ônibus já construído
     * @return o grafo composto
     */
    @Override
    public IGrafo<ILocal> construirComposto(IGrafo<ILocal> pedestre, IGrafo<ILocal> onibus) {
        if (pedestre == null || onibus == null) {
            throw new IllegalArgumentException("Os grafos pedestre e de ônibus são obrigatórios.");
        }
        IGrafo<ILocal> composto = new Grafo<>(true);

        ILista<Vertice<ILocal>> verticesPedestre = pedestre.getVertices();
        ILista<Vertice<ILocal>> verticesOnibus = onibus.getVertices();

        // 1. vértices das duas camadas
        for (Vertice<ILocal> v : verticesPedestre) composto.adicionarVertice(v.getValor());
        for (Vertice<ILocal> v : verticesOnibus) composto.adicionarVertice(v.getValor());

        // 2 e 3. cópia dos arcos de cada camada
        copiarArcos(verticesPedestre, composto);
        copiarArcos(verticesOnibus, composto);

        // 4. embarque e desembarque
        float espera = modeloCusto.esperaEmbarque();
        for (Vertice<ILocal> v : verticesOnibus) {
            ILocal paradaLinha = v.getValor();
            String id = paradaLinha.getId();
            int sep = id.indexOf(SEPARADOR_LINHA);
            if (sep < 0) continue;   // vértice fora da convenção: ignora

            String idFisica = id.substring(0, sep);
            String codigo = id.substring(sep + SEPARADOR_LINHA.length());
            ILocal fisica = buscarPorId(verticesPedestre, idFisica);
            if (fisica == null) continue;   // parada sem correspondente a pé: inacessível

            composto.adicionarAresta(fisica, paradaLinha, espera, codigo);
            composto.adicionarAresta(paradaLinha, fisica, 0f, ROTULO_DESEMBARQUE);
        }
        return composto;
    }

    // ================================================================ auxiliares

    private static void exigirMapa(IMapa mapa) {
        if (mapa == null) {
            throw new IllegalArgumentException("O mapa não pode ser nulo.");
        }
    }

    /** Insere todos os locais do mapa como vértices, na ordem do arquivo. */
    private static void adicionarTodosOsLocais(IGrafo<ILocal> grafo, IMapa mapa) {
        for (ILocal local : mapa.getLocais()) {
            grafo.adicionarVertice(local);
        }
    }

    /** Copia, um a um, os arcos de saída de cada vértice para o grafo de destino. */
    private static void copiarArcos(ILista<Vertice<ILocal>> vertices, IGrafo<ILocal> destino) {
        for (Vertice<ILocal> v : vertices) {
            for (IAresta<ILocal> a : v.getAdjacentes()) {
                destino.adicionarAresta(
                        a.getOrigem().getValor(), a.getDestino().getValor(), a.getPeso(), a.getRotulo());
            }
        }
    }

    /**
     * Devolve o vértice "parada@linha" já existente no grafo de ônibus ou cria um novo,
     * com o nome e as coordenadas da parada física. Reutilizar a mesma instância garante que
     * a linha forme uma cadeia contínua de arcos, e não pares soltos.
     */
    private static ILocal obterOuCriarParadaLinha(IGrafo<ILocal> grafo, ILocal parada, String codigo) {
        String id = parada.getId() + SEPARADOR_LINHA + codigo;
        ILocal existente = buscarPorId(grafo.getVertices(), id);
        if (existente != null) {
            return existente;
        }
        ILocal novo = new Local(
                id,
                parada.getNome() + " (linha " + codigo + ")",
                parada.getLatitude(),
                parada.getLongitude(),
                TipoLocal.PARADA_LINHA);
        grafo.adicionarVertice(novo);
        return novo;
    }

    /** Busca sequencial por id numa lista de vértices. O(V). */
    private static ILocal buscarPorId(ILista<Vertice<ILocal>> vertices, String id) {
        for (Vertice<ILocal> v : vertices) {
            if (v.getValor().getId().equals(id)) {
                return v.getValor();
            }
        }
        return null;
    }
}
