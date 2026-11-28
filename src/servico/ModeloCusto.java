package servico;

/**
 * Regras de tempo do sistema (seção 2 da especificação): único lugar que converte
 * metros em minutos.
 *
 * <p>Premissas de abstração:
 * <ul>
 *   <li>velocidades constantes por meio de transporte (configuráveis);</li>
 *   <li>em ciclovia, o tempo de bicicleta é multiplicado por 1/2;</li>
 *   <li>espera fixa de 8 minutos a cada embarque (inclusive em baldeação);</li>
 *   <li>o tempo de permanência do ônibus nas paradas é desprezado.</li>
 * </ul>
 *
 * <p>Conversão: minutos = metros / (km/h × 1000 / 60), pois 1 km/h equivale a
 * 1000/60 ≈ 16,67 metros por minuto.
 */
public class ModeloCusto implements IModeloCusto {

    /** Velocidade-padrão de caminhada, em km/h. */
    public static final float PADRAO_PE_KMH = 5f;
    /** Velocidade-padrão de bicicleta, em km/h. */
    public static final float PADRAO_BICICLETA_KMH = 15f;
    /** Velocidade-padrão do ônibus, em km/h. */
    public static final float PADRAO_ONIBUS_KMH = 20f;
    /** Espera-padrão a cada embarque, em minutos. */
    public static final float PADRAO_ESPERA_MIN = 8f;
    /** Fator aplicado ao tempo de bicicleta em ciclovia. */
    public static final float FATOR_CICLOVIA = 0.5f;

    private final float metrosPorMinutoPe;
    private final float metrosPorMinutoBicicleta;
    private final float metrosPorMinutoOnibus;
    private final float esperaEmbarque;

    /** Cria o modelo com os valores-padrão: 5, 15 e 20 km/h; espera de 8 min. */
    public ModeloCusto() {
        this(PADRAO_PE_KMH, PADRAO_BICICLETA_KMH, PADRAO_ONIBUS_KMH, PADRAO_ESPERA_MIN);
    }

    /**
     * Cria o modelo com velocidades e espera configuráveis.
     *
     * @param pe          velocidade de caminhada, em km/h (&gt; 0)
     * @param bicicleta   velocidade de bicicleta, em km/h (&gt; 0)
     * @param onibus      velocidade do ônibus, em km/h (&gt; 0)
     * @param esperaMin   espera a cada embarque, em minutos (&ge; 0)
     * @throws IllegalArgumentException se algum valor for inválido
     */
    public ModeloCusto(float pe, float bicicleta, float onibus, float esperaMin) {
        if (pe <= 0 || bicicleta <= 0 || onibus <= 0) {
            throw new IllegalArgumentException("As velocidades devem ser positivas.");
        }
        if (esperaMin < 0) {
            throw new IllegalArgumentException("A espera não pode ser negativa.");
        }
        this.metrosPorMinutoPe = kmhParaMetrosPorMinuto(pe);
        this.metrosPorMinutoBicicleta = kmhParaMetrosPorMinuto(bicicleta);
        this.metrosPorMinutoOnibus = kmhParaMetrosPorMinuto(onibus);
        this.esperaEmbarque = esperaMin;
    }

    @Override
    public float tempoCaminhada(double metros) {
        return minutos(metros, metrosPorMinutoPe);
    }

    @Override
    public float tempoBicicleta(double metros, boolean ciclovia) {
        float tempo = minutos(metros, metrosPorMinutoBicicleta);
        return ciclovia ? tempo * FATOR_CICLOVIA : tempo;
    }

    @Override
    public float tempoOnibus(double metros) {
        return minutos(metros, metrosPorMinutoOnibus);
    }

    @Override
    public float esperaEmbarque() {
        return esperaEmbarque;
    }

    // ------------------------------------------------------------ auxiliares

    /** 1 km/h = 1000 m / 60 min. */
    private static float kmhParaMetrosPorMinuto(float kmh) {
        return kmh * 1000f / 60f;
    }

    /** Divide a distância pela velocidade, recusando distâncias inválidas. */
    private static float minutos(double metros, float metrosPorMinuto) {
        if (metros < 0 || Double.isNaN(metros) || Double.isInfinite(metros)) {
            throw new IllegalArgumentException("Distância inválida: " + metros);
        }
        return (float) (metros / metrosPorMinuto);
    }
}
