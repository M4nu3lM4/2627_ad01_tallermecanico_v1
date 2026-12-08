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
    private static final String URL_CONEXION = "jdbc:mysql://3.82.24.109:3306/tallerMecanico?useSSL=false&serverTimezone=UTC";
    private static final String USUARIO = "root";
    private static final String CONTRASENA = "root";

    // Constantes SQL
    private static final String GET = "SELECT dni, nombre, telefono FROM clientes ORDER BY nombre";
    private static final String INSERT = "INSERT INTO clientes (dni, nombre, telefono) VALUES (?, ?, ?)";
    private static final String UPDATE = "UPDATE clientes SET nombre = ?, telefono = ? WHERE dni = ?";
    private static final String FIND = "SELECT dni, nombre, telefono FROM clientes WHERE dni = ?";
    private static final String DELETE = "DELETE FROM clientes WHERE dni = ?";
    // Consulta para evitar borrado de Cliente si tiene Trabajos (restricción adicional)
    private static final String CHECK_TRABAJOS = "SELECT COUNT(*) FROM trabajos WHERE cliente = ?";
    // Atributos
    private static Clientes instancia; // Para el patrón Singleton
    private Connection conexion;

    public static Clientes getInstancia() {
        if (instancia == null) {
            instancia = new Clientes();
        }
        return instancia;
    }

    //Establezco la conexion con la base de datos MySQL con JDBC
    @Override
    public void comenzar() {
        try {
            conexion = DriverManager.getConnection(URL_CONEXION, USUARIO, CONTRASENA);
            System.out.println("INFO: Conexión a MySQL para Clientes establecida con éxito.");
        } catch (SQLException e) {
            System.err.println("ERROR: No se pudo establecer la conexión a la base de datos."+ e.getMessage());
        }
    }

    //Cierro la conexion activa con la base de datos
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
                    listaClientes.add(new Cliente(nombre,dni,telefono));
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
        try (PreparedStatement pstmt = conexion.prepareStatement(INSERT)){
            // El índice de los parámetros comienza en 1
            pstmt.setString(1,cliente.getDni());
            pstmt.setString(2,cliente.getNombre());
            pstmt.setString(3,cliente.getTelefono());
            int filasAfectadas = pstmt.executeUpdate(); //para INSERT,UPDATE y DELETE
            if (filasAfectadas == 0){
                throw new TallerMecanicoExcepcion("ERROR: No se pudo insertar el cliente.");
            }
        }catch (SQLException e){
            System.err.println("ERROR: Error SQL al insertar un cliente" + e.getMessage());
        }
    }

    @Override
    public Cliente modificar(Cliente cliente, String nombre, String telefono) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(cliente,"No se puede modficiar un cliente nulo.");

        Cliente clienteExistente = buscar(cliente);
        if (clienteExistente == null){
            throw new TallerMecanicoExcepcion("ERROR: El cliente no existe en la base de datos a modificar.");
        }
        // Asigna los nuevos valores solo si son válidos, si no, usa los existentes
        String nuevoNombre = (nombre != null && nombre.matches(Cliente.ER_NOMBRE)) ? nombre : clienteExistente.getNombre();
        String nuevoTelefono =(telefono != null & telefono.matches(Cliente.ER_TELEFONO)) ? telefono : clienteExistente.getTelefono();

        try(PreparedStatement pstmt = conexion.prepareStatement(UPDATE)){
            pstmt.setString(1,nombre);
            pstmt.setString(2,telefono);
            pstmt.setString(3, cliente.getDni());

            int filasAfectadas = pstmt.executeUpdate();
            if (filasAfectadas > 0) {
                // Devolvemos el cliente actualizado con los nuevos datos
                return new Cliente(nuevoNombre, cliente.getDni(), nuevoTelefono);
            }
        }catch (SQLException e){
            System.err.println("ERROR: Error SQL al modificar cliente: " + e.getMessage());
            throw new TallerMecanicoExcepcion("Error al modificar cliente en la base de datos: " + e.getMessage());
        }
        return null;
    }

    @Override
    public Cliente buscar(Cliente cliente) {
        Objects.requireNonNull(cliente,"No se puede buscar un cliente nulo.");

        Cliente clienteEncontrado = null;
        try(PreparedStatement pstmt = conexion.prepareStatement(FIND)){
            pstmt.setString(1,cliente.getDni());

            try (ResultSet rs = pstmt.executeQuery()){
                if (rs.next()){
                    String dni = rs.getString("dni");
                    String nombre = rs.getString("nombre");
                    String telefono = rs.getString("telefono");
                    clienteEncontrado = new Cliente(nombre, dni, telefono);
                }
            }
        }catch (SQLException e){
            System.err.println("ERROR: Error SQL al buscar un cliente");
        }
        return clienteEncontrado;
    }

    @Override
    public void borrar(Cliente cliente) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(cliente,"No se puede borrar un cliente nulo");

        if (buscar(cliente)== null){
            throw new TallerMecanicoExcepcion("ERROR: El cliente a borrar no existe en la base de datos");
        }
        //Verifico si tiene trabajos asociados
        int trabajosAsociados = countTrabajos(cliente.getDni());
        if (trabajosAsociados > 0) {
            throw new TallerMecanicoExcepcion("ERROR: No se puede borrar el cliente porque tiene " + trabajosAsociados + " trabajo(s) asociado(s).");
        }

        //Si no hay trabajos asociados se hace el borrado
        try(PreparedStatement pstmt = conexion.prepareCall(DELETE)){
            pstmt.setString(1, cliente.getDni());
            int filasAfectadas = pstmt.executeUpdate();
            if (filasAfectadas == 0){
                throw new TallerMecanicoExcepcion("ERROR: El cliente no existe o no se puede borrar");
            }
        }catch (SQLException e){
            System.err.println("ERROR: Error SQL al borrar cliente: " + e.getMessage());
            throw new TallerMecanicoExcepcion("Error al borrar cliente en la base de datos: " + e.getMessage());
        }
    }
    //Hago este metodo para contar trabajos asociados a un dni
    private int countTrabajos(String dniCliente) {
        int count = 0;
        try (PreparedStatement pstmt = conexion.prepareStatement(CHECK_TRABAJOS)) {
            pstmt.setString(1, dniCliente);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    count = rs.getInt(1); // El resultado de COUNT(*) está en la primera columna
                }
            }
        } catch (SQLException e) {
            System.err.println("ADVERTENCIA: No se pudo verificar si el cliente tiene trabajos: " + e.getMessage());
            // Devolvemos 0 y asumimos que se puede borrar, o relanzamos excepción si el fallo es crítico.
            // Por simplicidad, asumimos 0 (sin trabajos).
        }
        return count;
    }
}
