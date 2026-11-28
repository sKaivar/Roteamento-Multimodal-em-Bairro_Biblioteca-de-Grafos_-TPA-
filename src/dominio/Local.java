package dominio;

public class Local implements ILocal {
    private final String id;
    private final String nome;
    private final double latitude;
    private final double longitude;
    private final TipoLocal tipo;
    private static final double METROS_POR_GRAU_LAT = 111_320.0;
    private static final double METROS_POR_GRAU_LON = 104_430.0; // 111 320 × cos(20,26°)

    public Local(String id, String nome, double latitude, double longitude, TipoLocal tipo) {
        this.id = id;
        this.nome = nome;
        this.latitude = latitude;
        this.longitude = longitude;
        this.tipo = tipo;
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public String getNome() {
        return nome;
    }

    @Override
    public double getLatitude() {
        return latitude;
    }

    @Override
    public double getLongitude() {
        return longitude;
    }

    @Override
    public TipoLocal getTipo() {
        return tipo;
    }

    @Override
    public double distanciaMetros(ILocal outro) {
        double dy = (outro.getLatitude()  - this.latitude)  * METROS_POR_GRAU_LAT;
        double dx = (outro.getLongitude() - this.longitude) * METROS_POR_GRAU_LON;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * Dois locais são iguais quando têm o mesmo id — o grafo procura vértices por
     * {@code equals}, então objetos distintos com o mesmo id representam o mesmo lugar.
     * Aceita qualquer {@link ILocal}, não só {@code Local}.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ILocal)) return false;
        return id.equals(((ILocal) o).getId());
    }

    /** Coerente com {@link #equals(Object)}: depende só do id. */
    @Override
    public int hashCode() {
        return id.hashCode();
    }

    /** Nome legível seguido do id, usado na busca em largura e nas mensagens. */
    @Override
    public String toString() {
        return nome + " [" + id + "]";
    }
}
