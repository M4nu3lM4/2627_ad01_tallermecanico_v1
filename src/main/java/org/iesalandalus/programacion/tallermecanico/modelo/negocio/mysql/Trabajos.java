package org.iesalandalus.programacion.tallermecanico.modelo.negocio.mysql;

import org.iesalandalus.programacion.tallermecanico.modelo.TallerMecanicoExcepcion;
import org.iesalandalus.programacion.tallermecanico.modelo.dominio.*;
import org.iesalandalus.programacion.tallermecanico.modelo.negocio.ITrabajos;

import java.sql.*;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;

public class Trabajos implements ITrabajos {
    // Constantes de Conexión
    private static final String URL_CONEXION = "jdbc:mysql://3.82.24.109:3306/tallerMecanico?useSSL=false&serverTimezone=UTC";
    private static final String USUARIO = "root";
    private static final String CONTRASENA = "root";

    // CONSTANTES SQL
    // Usamos la clave lógica (DNI + Matricula + Fecha) porque el objeto Java Trabajo no tiene ID.

    private static final String INSERT = "INSERT INTO trabajos (cliente, vehiculo, fechaInicio, fechaFin, horas, precioMaterial, tipo) VALUES (?, ?, ?, ?, ?, ?, ?)";
    private static final String FIND_BY_KEY = "SELECT * FROM trabajos WHERE cliente = ? AND vehiculo = ? AND fechaInicio = ?";
    private static final String DELETE = "DELETE FROM trabajos WHERE cliente = ? AND vehiculo = ? AND fechaInicio = ?";
    private static final String GET_ALL = "SELECT * FROM trabajos ORDER BY fechaInicio";
    private static final String GET_BY_CLIENTE = "SELECT * FROM trabajos WHERE cliente = ? ORDER BY fechaInicio";
    private static final String GET_BY_VEHICULO = "SELECT * FROM trabajos WHERE vehiculo = ? ORDER BY fechaInicio";

    // Actualizaciones usando clave compuesta
    private static final String UPDATE_HORAS = "UPDATE trabajos SET horas = IFNULL(horas, 0) + ? WHERE cliente = ? AND vehiculo = ? AND fechaInicio = ?";
    private static final String UPDATE_MATERIAL = "UPDATE trabajos SET precioMaterial = IFNULL(precioMaterial, 0) + ? WHERE cliente = ? AND vehiculo = ? AND fechaInicio = ?";
    private static final String UPDATE_FECHA_FIN = "UPDATE trabajos SET fechaFin = ? WHERE cliente = ? AND vehiculo = ? AND fechaInicio = ?";

    // Atributos
    private static Trabajos instancia;
    private Connection conexion;

    private Trabajos(){}

    public static Trabajos getInstancia() {
        if (instancia == null) {
            instancia = new Trabajos();
        }
        return instancia;
    }
    //Crea la conexion
    @Override
    public void comenzar() {
        try {
            conexion = DriverManager.getConnection(URL_CONEXION,USUARIO,CONTRASENA);
            System.out.println("INFO: Conexión a MySQL para Trabajos establecida con éxito");
        } catch (SQLException e) {
            System.err.println("ERROR: No se pudó establecer la conexión a la base de datos");
        }
    }
    //Cierro la conexion
    @Override
    public void terminar() {
        try {
            if (conexion == null && !conexion.isClosed()) {
                conexion.close();
                System.out.println("INFO: Conexión a MySQL para Trabajos cerrada con éxito.");
            }
        } catch (SQLException e) {
            System.err.println("ERROR: Error al cerrar la conexion: " + e.getMessage());
        }finally {
            conexion = null;
        }
    }
    //Obtengo la lista de trabajos
    @Override
    public List<Trabajo> get() {
        List<Trabajo> listaTrabajos = new ArrayList<>();
        try(Statement stmt = conexion.createStatement();
            ResultSet rs = stmt.executeQuery(GET_ALL)){
            while (rs.next()){
                listaTrabajos.add(construirTrabajoDesdeResultSet(rs));
            }
        } catch (SQLException e) {
            System.err.println("ERROR: Error al obtener la lista de trabajos: "+ e.getMessage());
        }
        return List.copyOf(listaTrabajos);
    }
    //Obtengo la lista de clientes
    @Override
    public List<Trabajo> get(Cliente cliente) {
        List<Trabajo> listaTrabajos = new ArrayList<>();
        try(PreparedStatement pstmt = conexion.prepareStatement(GET_BY_CLIENTE)){
            pstmt.setString(1, cliente.getDni());
            try(ResultSet rs = pstmt.executeQuery()){
                while (rs.next()){
                    listaTrabajos.add(construirTrabajoDesdeResultSet(rs));
                }
            }
        }catch(SQLException e){
            System.err.println("ERROR: Error al obtener trabajos por cliente: "+ e.getMessage());
        }
        return List.copyOf(listaTrabajos);
    }
    //Obtengo la lista de vehiculos
    @Override
    public List<Trabajo> get(Vehiculo vehiculo) {
        List<Trabajo> listaTrabajos = new ArrayList<>();
        try(PreparedStatement pstmt = conexion.prepareStatement(GET_BY_VEHICULO)){
            pstmt.setString(1, vehiculo.matricula());
            try(ResultSet rs = pstmt.executeQuery()){
                while (rs.next()){
                    listaTrabajos.add(construirTrabajoDesdeResultSet(rs));
                }
            }
        }catch(SQLException e){
            System.err.println("ERROR: Error al obtener trabajos por vehiculo: "+ e.getMessage());
        }
        return List.copyOf(listaTrabajos);
    }
    //Obtengo las estadisticas mensuales
    @Override
    public Map<TipoTrabajo, Integer> getEstadisticasMensuales(LocalDate mes) {
       Map<TipoTrabajo,Integer> estadisticas = new HashMap<>();
       estadisticas.put(TipoTrabajo.MECANICO,0);
       estadisticas.put(TipoTrabajo.REVISION,0);

       List<Trabajo> todos = get();
       for (Trabajo trabajo : todos){
           if (trabajo.getFechaInicio().getMonth().equals(mes.getMonth()) &&
                   trabajo.getFechaInicio().getYear() == mes.getYear()){

               if (trabajo instanceof Mecanico){
                   estadisticas.put(TipoTrabajo.MECANICO,estadisticas.get(TipoTrabajo.MECANICO)+1);
               } else if (trabajo instanceof Revision) {
                   estadisticas.put(TipoTrabajo.REVISION,estadisticas.get(TipoTrabajo.REVISION)+1);
               }
           }
       }
       return estadisticas;
    }
    //Inserta un trabajo en la base de datos
    @Override
    public void insertar(Trabajo trabajo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo,"No se puede insertar un trabajo nulo.");

        if (buscar(trabajo) != null) {
            throw new TallerMecanicoExcepcion("El trabajo ya existe en la base de datos.");
        }

        try (PreparedStatement pstmt = conexion.prepareStatement(INSERT)) {
            // El marcador de posición será representado en la sentencia SQL mediante el símbolo ?
            pstmt.setString(1, trabajo.getCliente().getDni());
            pstmt.setString(2, trabajo.getVehiculo().matricula());
            pstmt.setDate(3, java.sql.Date.valueOf(trabajo.getFechaInicio()));

            if (trabajo.getFechaFin() != null) {
                pstmt.setDate(4, java.sql.Date.valueOf(trabajo.getFechaFin()));
            } else {
                pstmt.setNull(4, java.sql.Types.DATE);
            }

            if (trabajo instanceof Mecanico mecanico) {
                pstmt.setInt(5, mecanico.getHoras());
                pstmt.setFloat(6, mecanico.getPrecioMaterial());
                pstmt.setString(7, "Mecánico");
            } else if (trabajo instanceof Revision revision) {
                // Ponemos 0 porque las columnas "horas" y "precioMaterial"
                // no se usan para las Revisiones en este diseño de tabla única.
                pstmt.setInt(5, 0);
                pstmt.setFloat(6, 0);
                pstmt.setString(7, "Revisión");
            }

            int filas = pstmt.executeUpdate();
            if (filas == 0) throw new TallerMecanicoExcepcion("No se pudo insertar el trabajo.");

        } catch (SQLException e) {
            System.err.println("ERROR SQL insertar: " + e.getMessage());
            throw new TallerMecanicoExcepcion("Error al insertar trabajo: " + e.getMessage());
        }
    }
    //Añade horas a los trabajos mecánicos
    @Override
    public Trabajo anadirHoras(Trabajo trabajo, int horas) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo,"El trabajo no puede ser nulo.");
        if (!(trabajo instanceof Mecanico )) throw new TallerMecanicoExcepcion("Solo se pueden añadir horas a trabajos mecánicos.");

        if (buscar(trabajo) == null){
            throw new TallerMecanicoExcepcion("El trabajo no existe en la base de datos.");
        }

        try(PreparedStatement pstmt = conexion.prepareStatement(UPDATE_HORAS)){
            pstmt.setInt(1,horas);
            //Parametros del where
            pstmt.setString(2,trabajo.getCliente().getDni());
            pstmt.setString(3,trabajo.getVehiculo().matricula());
            pstmt.setDate(4,Date.valueOf(trabajo.getFechaInicio()));

            if (pstmt.executeUpdate() == 0) throw new TallerMecanicoExcepcion("No se pudo actualizar las horas.");

            return buscar(trabajo);
        }catch (SQLException e){
            throw new TallerMecanicoExcepcion("Error al añadir horas: "+e.getMessage());
        }
    }
    //Añade precio material a los trabajos mecánicos
    @Override
    public Trabajo anadirPrecioMaterial(Trabajo trabajo, float precioMaterial) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo,"El trabajo no puede ser nulo.");

        if (!(trabajo instanceof Mecanico)) throw new TallerMecanicoExcepcion("Solo se puede añadir precio material a trabajos mecánicos.");

        if (buscar(trabajo) == null) {
            throw new TallerMecanicoExcepcion("El trabajo no existe en la base de datos.");
        }
            try(PreparedStatement pstmt = conexion.prepareStatement(UPDATE_MATERIAL)){
                pstmt.setFloat(1,precioMaterial);
                //Parametros del where
                pstmt.setString(2,trabajo.getCliente().getDni());
                pstmt.setString(3,trabajo.getVehiculo().matricula());
                pstmt.setDate(4,Date.valueOf(trabajo.getFechaInicio()));

                if (pstmt.executeUpdate() == 0)throw new TallerMecanicoExcepcion("No se pudo actualizar el precio material del trabajo.");

                return buscar(trabajo);
            }catch (SQLException e){
                throw new TallerMecanicoExcepcion("Error al añadir precio material: "+ e.getMessage());
            }
    }

    //Cierra un trabajo con la fecha fin
    @Override
    public Trabajo cerrar(Trabajo trabajo, LocalDate fechaFin) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo,"EL trabajo no puede ser nulo.");

        if (buscar(trabajo) == null){
            throw new TallerMecanicoExcepcion("El trabajo no existe en la base de datos.");
        }
        try(PreparedStatement pstmt = conexion.prepareStatement(UPDATE_FECHA_FIN)){
            pstmt.setDate(1,Date.valueOf(fechaFin));
            //Parametros del where
            pstmt.setString(2,trabajo.getCliente().getDni());
            pstmt.setString(3,trabajo.getVehiculo().matricula());
            pstmt.setDate(4,Date.valueOf(trabajo.getFechaInicio()));

            if (pstmt.executeUpdate() == 0)throw  new TallerMecanicoExcepcion("No se pudo cerrar el trabajo");

            return buscar(trabajo);
        }catch (SQLException e){
            throw new TallerMecanicoExcepcion("Error al cerrar el trabajo."+ e.getMessage());
        }
    }
    //Busca un trabajo por dni(cliente), matricula(Vehiculo) y fecha de inicio
    @Override
    public Trabajo buscar(Trabajo trabajo) {
        Objects.requireNonNull(trabajo,"No puedo buscar un trabajo nulo");

        try (PreparedStatement pstmt = conexion.prepareStatement(FIND_BY_KEY)) {
            //parámetros del where
            pstmt.setString(1, trabajo.getCliente().getDni());
            pstmt.setString(2, trabajo.getVehiculo().matricula());
            pstmt.setDate(3, java.sql.Date.valueOf(trabajo.getFechaInicio()));

            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return construirTrabajoDesdeResultSet(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("ERROR SQL buscar: " + e.getMessage());
        }
        return null;
    }
    //Borra un trabajo
    @Override
    public void borrar(Trabajo trabajo) throws TallerMecanicoExcepcion {
        Objects.requireNonNull(trabajo,"El trabajo a borrar no puede ser nulo.");

        if (buscar(trabajo) == null){
            throw new TallerMecanicoExcepcion("El trabajo a  borrar no existe.");
        }

        try(PreparedStatement pstmt = conexion.prepareStatement(DELETE)){
            //parametros del where
            pstmt.setString(1,trabajo.getCliente().getDni());
            pstmt.setString(2,trabajo.getVehiculo().matricula());
            pstmt.setDate(3,Date.valueOf(trabajo.getFechaInicio()));

            if (pstmt.executeUpdate() == 0)throw new TallerMecanicoExcepcion("no se pudo borrar el trabajo.");
        }catch (SQLException e){
            throw new TallerMecanicoExcepcion("Error al borrar el trabajo."+ e.getMessage());
        }
    }

    // Metodo auxiliar privado para convertir una fila del ResultSet en un objeto Trabajo.
    private Trabajo construirTrabajoDesdeResultSet(ResultSet rs) throws SQLException {
        String dniCliente = rs.getString("cliente");
        String matricula = rs.getString("vehiculo");
        LocalDate fechaInicio = rs.getDate("fechaInicio").toLocalDate();
        Date fechaFinSql = rs.getDate("fechaFin");
        LocalDate fechaFin = (fechaFinSql != null) ? fechaFinSql.toLocalDate() : null;
        String tipo = rs.getString("tipo");
        int horas = rs.getInt("horas");
        float precioMaterial = rs.getFloat("precioMaterial");

        Cliente clienteBusqueda = new Cliente("Dummy", dniCliente, "111111111");
        Vehiculo vehiculoBusqueda = new Vehiculo("Dummy", "Dummy", matricula);

        // buscar(): Busca un cliente por su identificador
        Cliente cliente = Clientes.getInstancia().buscar(clienteBusqueda);
        Vehiculo vehiculo = Vehiculos.getInstancia().buscar(vehiculoBusqueda);

        if (cliente == null || vehiculo == null) {
            // Si hay inconsistencia, devolvemos null o lanzamos error. Aquí optamos por manejo silencioso para no romper listas
            return null;
        }

        Trabajo trabajo;
        if ("Mecánico".equalsIgnoreCase(tipo)) {
            Mecanico mecanico = new Mecanico(cliente, vehiculo, fechaInicio);
            if (horas > 0) {
                try {
                    mecanico.anadirHoras(horas);
                } catch (TallerMecanicoExcepcion e) {
                    throw new RuntimeException(e);
                }
            }
            if (precioMaterial > 0) {
                try {
                    mecanico.anadirPrecioMaterial(precioMaterial);
                } catch (TallerMecanicoExcepcion e) {
                    throw new RuntimeException(e);
                }
            }
            trabajo = mecanico;
        } else {
            trabajo = new Revision(cliente, vehiculo, fechaInicio);
        }

        if (fechaFin != null) {
            try {
                trabajo.cerrar(fechaFin);
            } catch (TallerMecanicoExcepcion e) {
                throw new RuntimeException(e);
            }
        }
        return trabajo;
    }
}
