package org.iesalandalus.programacion.tallermecanico.modelo.negocio.mysql;

import org.iesalandalus.programacion.tallermecanico.modelo.TallerMecanicoExcepcion;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.Cliente;
import org.iesalandalus.programacion.tallermecanico.modelo.negocio.IClientes;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Clientes implements IClientes {
    // Constantes de Conexión
    private static final String URL_CONEXION = "jdbc:mysql://3.238.65.106:3306/tallermecanico?useSSL=false&serverTimezone=UTC";
    private static final String USUARIO = "root";
    private static final String CONTRASENA = "1234";

    // Constantes SQL
    private static final String GET = "SELECT dni, nombre, telefono FROM clientes ORDER BY nombre";
    private static final String INSERT = "INSERT INTO clientes (dni, nombre, telefono) VALUES (?, ?, ?)";
    private static final String UPDATE = "UPDATE clientes SET nombre = ?, telefono = ? WHERE dni = ?";
    private static final String FIND = "SELECT dni, nombre, telefono FROM clientes WHERE dni = ?";
    private static final String DELETE = "DELETE FROM clientes WHERE dni = ?";
    // Consulta para evitar borrado de Cliente si tiene Trabajos (restricción adicional)
    private static final String CHECK_TRABAJOS = "SELECT COUNT(*) FROM trabajos WHERE dniCliente = ?";

    // Atributos
    private static Clientes instancia; // Para el patrón Singleton
    private Connection conexion;

    public static Clientes getInstancia() {
        if (instancia == null) {
            instancia = new Clientes();
        }
        return instancia;
    }

    @Override
    public void comenzar() {
        try {
            conexion = DriverManager.getConnection(URL_CONEXION, USUARIO, CONTRASENA);
            System.out.println("INFO: Conexión a MySQL para Clientes establecida con éxito.");
        } catch (SQLException e) {
            System.err.println("ERROR: No se pudo establecer la conexión a la base de datos.");
        }
    }

    @Override
    public void terminar() {
        try {
            if (conexion == null && !conexion.isClosed()) {
                conexion.close();
                System.out.println("INFO: Conexión a MySQL para Clientes cerrada con éxito.");
            }
        } catch (SQLException e) {
            System.err.println("ERROR: Error al cerrar la conexion: " + e.getMessage());
        }finally {
            conexion = null;
        }
    }
    @Override
    public List<Cliente> get() {
        ArrayList<Cliente> listaClientes = new ArrayList<>();
        try (
            Statement stmt = conexion.createStatement();
            ResultSet rs = stmt.executeQuery(GET)){
                while(rs.next()){
                    String dni = rs.getString("dni");
                    String nombre = rs.getString("nombre");
                    String telefono = rs.getString("telefono");
                    listaClientes.add(new Cliente(dni,nombre,telefono));
                }
            }catch (SQLException e) {
                System.err.println("ERROR: Error al obtener la lista de clientes: " + e.getMessage());
        }
        return List.copyOf(listaClientes);
    }

    @Override
    public void insertar(Cliente cliente) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(cliente,"No se puede insertar un cliente nulo");

        if (buscar(cliente)!= null){
            throw new TallerMecanicoExcepcion("ERROR: El cliente ya existe en la base de datos");
        }
    }

    @Override
    public Cliente modificar(Cliente cliente, String nombre, String telefono) throws TallerMecanicoExcepcion {
        return null;
    }

    @Override
    public Cliente buscar(Cliente cliente) {
        return null;
    }

    @Override
    public void borrar(Cliente cliente) throws TallerMecanicoExcepcion {

    }
}
