import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.*;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

public class Database {
    private final String url;
    private final String username;
    private final String password;

    // Load PostgreSQL JDBC driver explicitly
    static {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            System.err.println("PostgreSQL JDBC driver not found on classpath!");
            System.err.println("For local testing: Download postgresql-42.6.0.jar and add to classpath");
            System.err.println("Or use Maven: mvn clean package && java -jar target/app.jar");
            throw new RuntimeException("PostgreSQL driver initialization failed", e);
        }
    }

    public Database(String url, String username, String password) throws SQLException {
        this.url      = url;
        this.username = username;
        this.password = password;
        
        // Test connection and initialize schema
        System.out.println("[DB] Initializing database schema...");
        try {
            initSchema();
            System.out.println("[DB] ✓ Schema initialized successfully");
        } catch (SQLException e) {
            System.err.println("[DB] ✗ Failed to initialize schema");
            System.err.println("[DB] Error: " + e.getMessage());
            throw e;
        }
    }

    private Connection getConnection() throws SQLException {
        try {
            return DriverManager.getConnection(url, username, password);
        } catch (SQLException e) {
            System.err.println("[DB] ✗ Connection failed!");
            System.err.println("[DB] URL: " + url.replaceAll(":[^:@]+@",":*****@"));
            System.err.println("[DB] User: " + username);
            System.err.println("[DB] Error: " + e.getMessage());
            throw e;
        }
    }

    private void initSchema() throws SQLException {
        String authSql =
            "CREATE TABLE IF NOT EXISTS authentication (" +
            "  id            UUID        PRIMARY KEY DEFAULT gen_random_uuid()," +
            "  username      TEXT        NOT NULL UNIQUE," +
            "  password_hash TEXT        NOT NULL," +
            "  created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()" +
            ")";

        String contactsSql =
            "CREATE TABLE IF NOT EXISTS contacts (" +
            "  id         UUID        PRIMARY KEY DEFAULT gen_random_uuid()," +
            "  user_id    UUID        NOT NULL REFERENCES authentication(id) ON DELETE CASCADE," +
            "  name       TEXT        NOT NULL," +
            "  phone      TEXT        NOT NULL DEFAULT ''," +
            "  email      TEXT        NOT NULL DEFAULT ''," +
            "  address    TEXT        NOT NULL DEFAULT ''," +
            "  category   TEXT        NOT NULL DEFAULT ''," +
            "  notes      TEXT        NOT NULL DEFAULT ''," +
            "  favorite   BOOLEAN     NOT NULL DEFAULT FALSE," +
            "  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()," +
            "  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()" +
            ")";

        // Hospital Management Tables
        String patientsSql =
            "CREATE TABLE IF NOT EXISTS patients (" +
            "  id              UUID        PRIMARY KEY DEFAULT gen_random_uuid()," +
            "  user_id         UUID        NOT NULL REFERENCES authentication(id) ON DELETE CASCADE," +
            "  name            TEXT        NOT NULL," +
            "  phone           TEXT        NOT NULL DEFAULT ''," +
            "  email           TEXT        NOT NULL DEFAULT ''," +
            "  date_of_birth   DATE        NOT NULL DEFAULT CURRENT_DATE," +
            "  gender          TEXT        NOT NULL DEFAULT 'Other'," +
            "  address         TEXT        NOT NULL DEFAULT ''," +
            "  medical_history TEXT        NOT NULL DEFAULT ''," +
            "  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()," +
            "  updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()" +
            ")";

        String doctorsSql =
            "CREATE TABLE IF NOT EXISTS doctors (" +
            "  id                UUID        PRIMARY KEY DEFAULT gen_random_uuid()," +
            "  user_id           UUID        NOT NULL REFERENCES authentication(id) ON DELETE CASCADE," +
            "  name              TEXT        NOT NULL," +
            "  phone             TEXT        NOT NULL DEFAULT ''," +
            "  email             TEXT        NOT NULL DEFAULT ''," +
            "  specialty         TEXT        NOT NULL DEFAULT ''," +
            "  qualifications    TEXT        NOT NULL DEFAULT ''," +
            "  license_number    TEXT        NOT NULL DEFAULT ''," +
            "  available_days    TEXT        NOT NULL DEFAULT ''," +
            "  consultation_fee  TEXT        NOT NULL DEFAULT '0'," +
            "  created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()," +
            "  updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()" +
            ")";

        String appointmentsSql =
            "CREATE TABLE IF NOT EXISTS appointments (" +
            "  id                UUID        PRIMARY KEY DEFAULT gen_random_uuid()," +
            "  user_id           UUID        NOT NULL REFERENCES authentication(id) ON DELETE CASCADE," +
            "  patient_id        UUID        NOT NULL REFERENCES patients(id) ON DELETE CASCADE," +
            "  doctor_id         UUID        NOT NULL REFERENCES doctors(id) ON DELETE CASCADE," +
            "  appointment_date  TIMESTAMPTZ NOT NULL," +
            "  reason            TEXT        NOT NULL DEFAULT ''," +
            "  status            TEXT        NOT NULL DEFAULT 'Scheduled'," +
            "  notes             TEXT        NOT NULL DEFAULT ''," +
            "  created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()," +
            "  updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()" +
            ")";

        // Safe migrations for existing deployments that have old schema
        String addCategory  = "ALTER TABLE contacts ADD COLUMN IF NOT EXISTS category TEXT NOT NULL DEFAULT ''";
        String addFavorite  = "ALTER TABLE contacts ADD COLUMN IF NOT EXISTS favorite BOOLEAN NOT NULL DEFAULT FALSE";

        String idxUser      = "CREATE INDEX IF NOT EXISTS idx_contacts_user_id  ON contacts(user_id)";
        String idxName      = "CREATE INDEX IF NOT EXISTS idx_contacts_name     ON contacts(user_id, lower(name))";
        String idxFavorite  = "CREATE INDEX IF NOT EXISTS idx_contacts_favorite ON contacts(user_id, favorite)";
        String idxCategory  = "CREATE INDEX IF NOT EXISTS idx_contacts_category ON contacts(user_id, category)";

        // Hospital indexes
        String idxPatientsUser    = "CREATE INDEX IF NOT EXISTS idx_patients_user_id    ON patients(user_id)";
        String idxPatientsName    = "CREATE INDEX IF NOT EXISTS idx_patients_name       ON patients(user_id, lower(name))";
        String idxDoctorsUser     = "CREATE INDEX IF NOT EXISTS idx_doctors_user_id     ON doctors(user_id)";
        String idxDoctorsName     = "CREATE INDEX IF NOT EXISTS idx_doctors_name        ON doctors(user_id, lower(name))";
        String idxDoctorsSpecial  = "CREATE INDEX IF NOT EXISTS idx_doctors_specialty   ON doctors(user_id, specialty)";
        String idxApptUser        = "CREATE INDEX IF NOT EXISTS idx_appointments_user_id ON appointments(user_id)";
        String idxApptDate        = "CREATE INDEX IF NOT EXISTS idx_appointments_date    ON appointments(appointment_date)";
        String idxApptStatus      = "CREATE INDEX IF NOT EXISTS idx_appointments_status  ON appointments(status)";

        try (Connection c = getConnection(); Statement st = c.createStatement()) {
            // Create authentication table
            System.out.println("[DB] Creating authentication table...");
            st.execute(authSql);
            
            // Create contacts table
            System.out.println("[DB] Creating contacts table...");
            st.execute(contactsSql);
            
            // Create hospital tables
            System.out.println("[DB] Creating patients table...");
            st.execute(patientsSql);
            System.out.println("[DB] Creating doctors table...");
            st.execute(doctorsSql);
            System.out.println("[DB] Creating appointments table...");
            st.execute(appointmentsSql);
            
            // Add columns if missing (for migrations)
            System.out.println("[DB] Applying schema migrations...");
            st.execute(addCategory);
            st.execute(addFavorite);
            
            // Create indexes for performance
            System.out.println("[DB] Creating indexes...");
            st.execute(idxUser);
            st.execute(idxName);
            st.execute(idxFavorite);
            st.execute(idxCategory);
            st.execute(idxPatientsUser);
            st.execute(idxPatientsName);
            st.execute(idxDoctorsUser);
            st.execute(idxDoctorsName);
            st.execute(idxDoctorsSpecial);
            st.execute(idxApptUser);
            st.execute(idxApptDate);
            st.execute(idxApptStatus);
        } catch (SQLException e) {
            System.err.println("[DB] ✗ Schema initialization error: " + e.getMessage());
            throw e;
        }
    }

    // ── Authentication ────────────────────────────────────────────────────────

    public static String hashPassword(String plain) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            return computeHash(salt, plain);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    private static String computeHash(byte[] salt, String plain) throws NoSuchAlgorithmException {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update(salt);
        md.update(plain.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(salt) + ":" +
               Base64.getEncoder().encodeToString(md.digest());
    }

    public static boolean verifyPassword(String plain, String stored) {
        try {
            String[] p = stored.split(":", 2);
            if (p.length != 2) return false;
            byte[] salt = Base64.getDecoder().decode(p[0]);
            return computeHash(salt, plain).equals(stored);
        } catch (Exception e) { return false; }
    }

    public User createUser(String uname, String plain) throws SQLException {
        String sql = "INSERT INTO authentication (username, password_hash) VALUES (?,?) RETURNING id";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, uname);
            ps.setString(2, hashPassword(plain));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new User(rs.getString("id"), uname);
            }
        }
    }

    public boolean userExists(String uname) throws SQLException {
        String sql = "SELECT 1 FROM authentication WHERE username=?";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, uname);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public User validateUser(String uname, String plain) throws SQLException {
        String sql = "SELECT id, password_hash FROM authentication WHERE username=?";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, uname);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                if (!verifyPassword(plain, rs.getString("password_hash"))) return null;
                return new User(rs.getString("id"), uname);
            }
        }
    }

    // ── Contacts — list/search ─────────────────────────────────────────────────

    /**
     * List contacts with optional filters.
     * @param userId   owner
     * @param search   partial match on name/phone/email (null = no filter)
     * @param category exact match on category (null = no filter)
     * @param favOnly  true = only favorites
     * @param sort     "name_asc" | "name_desc" | "recent" (default: name_asc)
     */
    public List<Contact> listContacts(String userId, String search, String category,
                                      boolean favOnly, String sort) throws SQLException {
        StringBuilder sql = new StringBuilder(
            "SELECT id,name,phone,email,address,category,notes,favorite,created_at,updated_at " +
            "FROM contacts WHERE user_id=?::uuid");

        List<Object> params = new ArrayList<>();
        params.add(userId);

        if (search != null && !search.isBlank()) {
            sql.append(" AND (lower(name) LIKE ? OR lower(phone) LIKE ? OR lower(email) LIKE ?)");
            String pat = "%" + search.toLowerCase().trim() + "%";
            params.add(pat); params.add(pat); params.add(pat);
        }
        if (category != null && !category.isBlank()) {
            sql.append(" AND category=?");
            params.add(category);
        }
        if (favOnly) {
            sql.append(" AND favorite=TRUE");
        }

        switch (sort == null ? "name_asc" : sort) {
            case "name_desc" -> sql.append(" ORDER BY lower(name) DESC");
            case "recent"    -> sql.append(" ORDER BY created_at DESC");
            default          -> sql.append(" ORDER BY lower(name) ASC");
        }

        List<Contact> result = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mapRow(rs));
            }
        }
        return result;
    }

    public Contact getById(String id, String userId) throws SQLException {
        String sql =
            "SELECT id,name,phone,email,address,category,notes,favorite,created_at,updated_at " +
            "FROM contacts WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    // ── Contacts — CRUD ───────────────────────────────────────────────────────

    public Contact createContact(String userId, String name, String phone, String email,
                                 String address, String category, String notes,
                                 boolean favorite) throws SQLException {
        String sql =
            "INSERT INTO contacts (user_id,name,phone,email,address,category,notes,favorite) " +
            "VALUES (?::uuid,?,?,?,?,?,?,?) RETURNING id";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, userId);
            ps.setString(2, name);
            ps.setString(3, nn(phone));
            ps.setString(4, nn(email));
            ps.setString(5, nn(address));
            ps.setString(6, nn(category));
            ps.setString(7, nn(notes));
            ps.setBoolean(8, favorite);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return getByIdInternal(c, rs.getString("id"));
            }
        }
    }

    public Contact updateContact(String id, String userId, String name, String phone,
                                 String email, String address, String category,
                                 String notes, boolean favorite) throws SQLException {
        String sql =
            "UPDATE contacts SET name=?,phone=?,email=?,address=?,category=?,notes=?," +
            "favorite=?,updated_at=NOW() " +
            "WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, nn(phone));
            ps.setString(3, nn(email));
            ps.setString(4, nn(address));
            ps.setString(5, nn(category));
            ps.setString(6, nn(notes));
            ps.setBoolean(7, favorite);
            ps.setString(8, id);
            ps.setString(9, userId);
            if (ps.executeUpdate() == 0) return null;
            return getByIdInternal(c, id);
        }
    }

    public Contact toggleFavorite(String id, String userId) throws SQLException {
        String sql =
            "UPDATE contacts SET favorite = NOT favorite, updated_at=NOW() " +
            "WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            if (ps.executeUpdate() == 0) return null;
            return getByIdInternal(c, id);
        }
    }

    public boolean deleteContact(String id, String userId) throws SQLException {
        String sql = "DELETE FROM contacts WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    // ── Patients — CRUD ───────────────────────────────────────────────────────

    public List<Patient> listPatients(String userId, String search) throws SQLException {
        StringBuilder sql = new StringBuilder(
            "SELECT id,name,phone,email,date_of_birth,gender,address,medical_history,created_at,updated_at " +
            "FROM patients WHERE user_id=?::uuid");
        
        List<Object> params = new ArrayList<>();
        params.add(userId);
        
        if (search != null && !search.isBlank()) {
            sql.append(" AND (lower(name) LIKE ? OR lower(phone) LIKE ? OR lower(email) LIKE ?)");
            String pat = "%" + search.toLowerCase().trim() + "%";
            params.add(pat); params.add(pat); params.add(pat);
        }
        
        sql.append(" ORDER BY lower(name) ASC");
        
        List<Patient> result = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mapPatient(rs));
            }
        }
        return result;
    }

    public Patient getPatientById(String id, String userId) throws SQLException {
        String sql = 
            "SELECT id,name,phone,email,date_of_birth,gender,address,medical_history,created_at,updated_at " +
            "FROM patients WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapPatient(rs) : null;
            }
        }
    }

    public Patient createPatient(String userId, String name, String phone, String email,
                                String dateOfBirth, String gender, String address,
                                String medicalHistory) throws SQLException {
        String sql = 
            "INSERT INTO patients (user_id,name,phone,email,date_of_birth,gender,address,medical_history) " +
            "VALUES (?::uuid,?,?,?,?::date,?,?,?) RETURNING id";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, userId);
            ps.setString(2, name);
            ps.setString(3, nn(phone));
            ps.setString(4, nn(email));
            ps.setString(5, nn(dateOfBirth));
            ps.setString(6, nn(gender));
            ps.setString(7, nn(address));
            ps.setString(8, nn(medicalHistory));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return getPatientByIdInternal(c, rs.getString("id"));
            }
        }
    }

    public Patient updatePatient(String id, String userId, String name, String phone, String email,
                                String dateOfBirth, String gender, String address,
                                String medicalHistory) throws SQLException {
        String sql = 
            "UPDATE patients SET name=?,phone=?,email=?,date_of_birth=?::date,gender=?,address=?," +
            "medical_history=?,updated_at=NOW() WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, nn(phone));
            ps.setString(3, nn(email));
            ps.setString(4, nn(dateOfBirth));
            ps.setString(5, nn(gender));
            ps.setString(6, nn(address));
            ps.setString(7, nn(medicalHistory));
            ps.setString(8, id);
            ps.setString(9, userId);
            if (ps.executeUpdate() == 0) return null;
            return getPatientByIdInternal(c, id);
        }
    }

    public boolean deletePatient(String id, String userId) throws SQLException {
        String sql = "DELETE FROM patients WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    // ── Doctors — CRUD ────────────────────────────────────────────────────────

    public List<Doctor> listDoctors(String userId, String search) throws SQLException {
        StringBuilder sql = new StringBuilder(
            "SELECT id,name,phone,email,specialty,qualifications,license_number,available_days,consultation_fee," +
            "created_at,updated_at FROM doctors WHERE user_id=?::uuid");
        
        List<Object> params = new ArrayList<>();
        params.add(userId);
        
        if (search != null && !search.isBlank()) {
            sql.append(" AND (lower(name) LIKE ? OR lower(specialty) LIKE ?)");
            String pat = "%" + search.toLowerCase().trim() + "%";
            params.add(pat); params.add(pat);
        }
        
        sql.append(" ORDER BY lower(name) ASC");
        
        List<Doctor> result = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mapDoctor(rs));
            }
        }
        return result;
    }

    public Doctor getDoctorById(String id, String userId) throws SQLException {
        String sql = 
            "SELECT id,name,phone,email,specialty,qualifications,license_number,available_days,consultation_fee," +
            "created_at,updated_at FROM doctors WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDoctor(rs) : null;
            }
        }
    }

    public Doctor createDoctor(String userId, String name, String phone, String email,
                              String specialty, String qualifications, String licenseNumber,
                              String availableDays, String consultationFee) throws SQLException {
        String sql = 
            "INSERT INTO doctors (user_id,name,phone,email,specialty,qualifications,license_number," +
            "available_days,consultation_fee) " +
            "VALUES (?::uuid,?,?,?,?,?,?,?,?) RETURNING id";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, userId);
            ps.setString(2, name);
            ps.setString(3, nn(phone));
            ps.setString(4, nn(email));
            ps.setString(5, nn(specialty));
            ps.setString(6, nn(qualifications));
            ps.setString(7, nn(licenseNumber));
            ps.setString(8, nn(availableDays));
            ps.setString(9, nn(consultationFee));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return getDoctorByIdInternal(c, rs.getString("id"));
            }
        }
    }

    public Doctor updateDoctor(String id, String userId, String name, String phone, String email,
                              String specialty, String qualifications, String licenseNumber,
                              String availableDays, String consultationFee) throws SQLException {
        String sql = 
            "UPDATE doctors SET name=?,phone=?,email=?,specialty=?,qualifications=?,license_number=?," +
            "available_days=?,consultation_fee=?,updated_at=NOW() WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, nn(phone));
            ps.setString(3, nn(email));
            ps.setString(4, nn(specialty));
            ps.setString(5, nn(qualifications));
            ps.setString(6, nn(licenseNumber));
            ps.setString(7, nn(availableDays));
            ps.setString(8, nn(consultationFee));
            ps.setString(9, id);
            ps.setString(10, userId);
            if (ps.executeUpdate() == 0) return null;
            return getDoctorByIdInternal(c, id);
        }
    }

    public boolean deleteDoctor(String id, String userId) throws SQLException {
        String sql = "DELETE FROM doctors WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    // ── Appointments — CRUD ───────────────────────────────────────────────────

    public List<Appointment> listAppointments(String userId, String statusFilter) throws SQLException {
        StringBuilder sql = new StringBuilder(
            "SELECT a.id,a.patient_id,a.doctor_id,a.appointment_date,a.reason,a.status,a.notes," +
            "a.created_at,a.updated_at,p.name as patient_name,d.name as doctor_name,d.specialty " +
            "FROM appointments a " +
            "LEFT JOIN patients p ON a.patient_id=p.id " +
            "LEFT JOIN doctors d ON a.doctor_id=d.id " +
            "WHERE a.user_id=?::uuid");
        
        List<Object> params = new ArrayList<>();
        params.add(userId);
        
        if (statusFilter != null && !statusFilter.isBlank()) {
            sql.append(" AND a.status=?");
            params.add(statusFilter);
        }
        
        sql.append(" ORDER BY a.appointment_date DESC");
        
        List<Appointment> result = new ArrayList<>();
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mapAppointment(rs));
            }
        }
        return result;
    }

    public Appointment getAppointmentById(String id, String userId) throws SQLException {
        String sql = 
            "SELECT a.id,a.patient_id,a.doctor_id,a.appointment_date,a.reason,a.status,a.notes," +
            "a.created_at,a.updated_at,p.name as patient_name,d.name as doctor_name,d.specialty " +
            "FROM appointments a " +
            "LEFT JOIN patients p ON a.patient_id=p.id " +
            "LEFT JOIN doctors d ON a.doctor_id=d.id " +
            "WHERE a.id=?::uuid AND a.user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapAppointment(rs) : null;
            }
        }
    }

    public Appointment createAppointment(String userId, String patientId, String doctorId,
                                        String appointmentDate, String reason, String status,
                                        String notes) throws SQLException {
        String sql = 
            "INSERT INTO appointments (user_id,patient_id,doctor_id,appointment_date,reason,status,notes) " +
            "VALUES (?::uuid,?::uuid,?::uuid,?::timestamptz,?,?,?) RETURNING id";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, userId);
            ps.setString(2, patientId);
            ps.setString(3, doctorId);
            ps.setString(4, appointmentDate);
            ps.setString(5, nn(reason));
            ps.setString(6, nn(status));
            ps.setString(7, nn(notes));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return getAppointmentByIdInternal(c, rs.getString("id"), userId);
            }
        }
    }

    public Appointment updateAppointment(String id, String userId, String patientId, String doctorId,
                                        String appointmentDate, String reason, String status,
                                        String notes) throws SQLException {
        String sql = 
            "UPDATE appointments SET patient_id=?::uuid,doctor_id=?::uuid,appointment_date=?::timestamptz," +
            "reason=?,status=?,notes=?,updated_at=NOW() WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, patientId);
            ps.setString(2, doctorId);
            ps.setString(3, appointmentDate);
            ps.setString(4, nn(reason));
            ps.setString(5, nn(status));
            ps.setString(6, nn(notes));
            ps.setString(7, id);
            ps.setString(8, userId);
            if (ps.executeUpdate() == 0) return null;
            return getAppointmentByIdInternal(c, id, userId);
        }
    }

    public boolean deleteAppointment(String id, String userId) throws SQLException {
        String sql = "DELETE FROM appointments WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateAppointmentStatus(String id, String userId, String newStatus) throws SQLException {
        String sql = "UPDATE appointments SET status=?,updated_at=NOW() WHERE id=?::uuid AND user_id=?::uuid";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, newStatus);
            ps.setString(2, id);
            ps.setString(3, userId);
            return ps.executeUpdate() > 0;
        }
    }

    // ── Dashboard stats ───────────────────────────────────────────────────────

    /** Returns: hospital stats including total patients, doctors, appointments */
    public String getDashboardStats(String userId) throws SQLException {
        String patientsSql  = "SELECT COUNT(*) FROM patients WHERE user_id=?::uuid";
        String doctorsSql   = "SELECT COUNT(*) FROM doctors WHERE user_id=?::uuid";
        String appointmentsSql = "SELECT COUNT(*) FROM appointments WHERE user_id=?::uuid AND status='Scheduled'";
        String completedSql = "SELECT COUNT(*) FROM appointments WHERE user_id=?::uuid AND status='Completed'";
        String recentApptSql = 
            "SELECT a.id,a.patient_id,a.doctor_id,a.appointment_date,a.reason,a.status,a.notes," +
            "a.created_at,a.updated_at,p.name as patient_name,d.name as doctor_name,d.specialty " +
            "FROM appointments a " +
            "LEFT JOIN patients p ON a.patient_id=p.id " +
            "LEFT JOIN doctors d ON a.doctor_id=d.id " +
            "WHERE a.user_id=?::uuid ORDER BY a.appointment_date DESC LIMIT 5";

        long patients = 0, doctors = 0, scheduled = 0, completed = 0;
        try (Connection c = getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(patientsSql)) {
                ps.setString(1, userId);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) patients = rs.getLong(1); }
            }
            try (PreparedStatement ps = c.prepareStatement(doctorsSql)) {
                ps.setString(1, userId);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) doctors = rs.getLong(1); }
            }
            try (PreparedStatement ps = c.prepareStatement(appointmentsSql)) {
                ps.setString(1, userId);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) scheduled = rs.getLong(1); }
            }
            try (PreparedStatement ps = c.prepareStatement(completedSql)) {
                ps.setString(1, userId);
                try (ResultSet rs = ps.executeQuery()) { if (rs.next()) completed = rs.getLong(1); }
            }

            StringBuilder recent = new StringBuilder("[");
            try (PreparedStatement ps = c.prepareStatement(recentApptSql)) {
                ps.setString(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    boolean first = true;
                    while (rs.next()) {
                        if (!first) recent.append(",");
                        recent.append(toJson(mapAppointment(rs)));
                        first = false;
                    }
                }
            }
            recent.append("]");

            return "{" +
                "\"patients\":"    + patients + "," +
                "\"doctors\":"     + doctors + "," +
                "\"scheduled\":"   + scheduled + "," +
                "\"completed\":"   + completed + "," +
                "\"recentAppointments\":" + recent +
                "}";
        }
    }

    // ── Categories list ───────────────────────────────────────────────────────

    /** Returns the distinct categories in use by this user, plus the fixed set. */
    public List<String> getCategories() {
        return List.of("Family", "Friends", "Work", "College", "Other");
    }

    // ── Import / Export ───────────────────────────────────────────────────────

    /** Returns all contacts as CSV (name,phone,email,address,category,notes,favorite) */
    public String exportCsv(String userId) throws SQLException {
        StringBuilder sb = new StringBuilder("name,phone,email,address,category,notes,favorite\n");
        String sql =
            "SELECT name,phone,email,address,category,notes,favorite " +
            "FROM contacts WHERE user_id=?::uuid ORDER BY lower(name) ASC";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sb.append(csvField(rs.getString("name"))).append(",")
                      .append(csvField(rs.getString("phone"))).append(",")
                      .append(csvField(rs.getString("email"))).append(",")
                      .append(csvField(rs.getString("address"))).append(",")
                      .append(csvField(rs.getString("category"))).append(",")
                      .append(csvField(rs.getString("notes"))).append(",")
                      .append(rs.getBoolean("favorite")).append("\n");
                }
            }
        }
        return sb.toString();
    }

    /** Parses CSV (skipping header) and bulk-inserts; returns count inserted. */
    public int importCsv(String userId, String csv) throws SQLException {
        String[] lines = csv.split("\\r?\\n");
        int count = 0;
        String sql =
            "INSERT INTO contacts (user_id,name,phone,email,address,category,notes,favorite) " +
            "VALUES (?::uuid,?,?,?,?,?,?,?)";
        try (Connection c = getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 1; i < lines.length; i++) {  // skip header
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                String[] cols = parseCsvLine(line);
                if (cols.length < 1 || cols[0].isBlank()) continue;
                ps.setString(1, userId);
                ps.setString(2, cols.length > 0 ? cols[0].trim() : "");
                ps.setString(3, cols.length > 1 ? cols[1].trim() : "");
                ps.setString(4, cols.length > 2 ? cols[2].trim() : "");
                ps.setString(5, cols.length > 3 ? cols[3].trim() : "");
                ps.setString(6, cols.length > 4 ? cols[4].trim() : "");
                ps.setString(7, cols.length > 5 ? cols[5].trim() : "");
                ps.setBoolean(8, cols.length > 6 && "true".equalsIgnoreCase(cols[6].trim()));
                ps.addBatch();
                count++;
            }
            if (count > 0) ps.executeBatch();
        }
        return count;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Contact getByIdInternal(Connection c, String id) throws SQLException {
        String sql =
            "SELECT id,name,phone,email,address,category,notes,favorite,created_at,updated_at " +
            "FROM contacts WHERE id=?::uuid";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    private Patient getPatientByIdInternal(Connection c, String id) throws SQLException {
        String sql = 
            "SELECT id,name,phone,email,date_of_birth,gender,address,medical_history,created_at,updated_at " +
            "FROM patients WHERE id=?::uuid";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapPatient(rs) : null;
            }
        }
    }

    private Doctor getDoctorByIdInternal(Connection c, String id) throws SQLException {
        String sql = 
            "SELECT id,name,phone,email,specialty,qualifications,license_number,available_days,consultation_fee," +
            "created_at,updated_at FROM doctors WHERE id=?::uuid";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDoctor(rs) : null;
            }
        }
    }

    private Appointment getAppointmentByIdInternal(Connection c, String id, String userId) throws SQLException {
        String sql = 
            "SELECT a.id,a.patient_id,a.doctor_id,a.appointment_date,a.reason,a.status,a.notes," +
            "a.created_at,a.updated_at,p.name as patient_name,d.name as doctor_name,d.specialty " +
            "FROM appointments a " +
            "LEFT JOIN patients p ON a.patient_id=p.id " +
            "LEFT JOIN doctors d ON a.doctor_id=d.id " +
            "WHERE a.id=?::uuid AND a.user_id=?::uuid";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            ps.setString(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapAppointment(rs) : null;
            }
        }
    }

    private Contact mapRow(ResultSet rs) throws SQLException {
        return new Contact(
            rs.getString("id"),
            rs.getString("name"),
            nn(rs.getString("phone")),
            nn(rs.getString("email")),
            nn(rs.getString("address")),
            nn(rs.getString("category")),
            nn(rs.getString("notes")),
            rs.getBoolean("favorite"),
            ts(rs.getTimestamp("created_at")),
            ts(rs.getTimestamp("updated_at"))
        );
    }

    private Patient mapPatient(ResultSet rs) throws SQLException {
        return new Patient(
            rs.getString("id"),
            rs.getString("name"),
            nn(rs.getString("phone")),
            nn(rs.getString("email")),
            rs.getString("date_of_birth"),
            nn(rs.getString("gender")),
            nn(rs.getString("address")),
            nn(rs.getString("medical_history")),
            ts(rs.getTimestamp("created_at")),
            ts(rs.getTimestamp("updated_at"))
        );
    }

    private Doctor mapDoctor(ResultSet rs) throws SQLException {
        return new Doctor(
            rs.getString("id"),
            rs.getString("name"),
            nn(rs.getString("phone")),
            nn(rs.getString("email")),
            nn(rs.getString("specialty")),
            nn(rs.getString("qualifications")),
            nn(rs.getString("license_number")),
            nn(rs.getString("available_days")),
            nn(rs.getString("consultation_fee")),
            ts(rs.getTimestamp("created_at")),
            ts(rs.getTimestamp("updated_at"))
        );
    }

    private Appointment mapAppointment(ResultSet rs) throws SQLException {
        Appointment a = new Appointment(
            rs.getString("id"),
            rs.getString("patient_id"),
            rs.getString("doctor_id"),
            ts(rs.getTimestamp("appointment_date")),
            nn(rs.getString("reason")),
            nn(rs.getString("status")),
            nn(rs.getString("notes")),
            ts(rs.getTimestamp("created_at")),
            ts(rs.getTimestamp("updated_at"))
        );
        a.setPatientName(nn(rs.getString("patient_name")));
        a.setDoctorName(nn(rs.getString("doctor_name")));
        a.setDoctorSpecialty(nn(rs.getString("specialty")));
        return a;
    }

    static String toJson(Contact c) {
        return "{" +
            "\"id\":"         + q(c.getId())        + "," +
            "\"name\":"       + q(c.getName())      + "," +
            "\"phone\":"      + q(c.getPhone())     + "," +
            "\"email\":"      + q(c.getEmail())     + "," +
            "\"address\":"    + q(c.getAddress())   + "," +
            "\"category\":"   + q(c.getCategory())  + "," +
            "\"notes\":"      + q(c.getNotes())     + "," +
            "\"favorite\":"   + c.isFavorite()      + "," +
            "\"createdAt\":"  + q(c.getCreatedAt()) + "," +
            "\"updatedAt\":"  + q(c.getUpdatedAt()) +
            "}";
    }

    static String toJson(Patient p) {
        return "{" +
            "\"id\":"              + q(p.getId())               + "," +
            "\"name\":"            + q(p.getName())             + "," +
            "\"phone\":"           + q(p.getPhone())            + "," +
            "\"email\":"           + q(p.getEmail())            + "," +
            "\"dateOfBirth\":"     + q(p.getDateOfBirth())      + "," +
            "\"gender\":"          + q(p.getGender())           + "," +
            "\"address\":"         + q(p.getAddress())          + "," +
            "\"medicalHistory\":"  + q(p.getMedicalHistory())   + "," +
            "\"createdAt\":"       + q(p.getCreatedAt())        + "," +
            "\"updatedAt\":"       + q(p.getUpdatedAt()) +
            "}";
    }

    static String toJson(Doctor d) {
        return "{" +
            "\"id\":"                + q(d.getId())                   + "," +
            "\"name\":"              + q(d.getName())                 + "," +
            "\"phone\":"             + q(d.getPhone())                + "," +
            "\"email\":"             + q(d.getEmail())                + "," +
            "\"specialty\":"         + q(d.getSpecialty())            + "," +
            "\"qualifications\":"    + q(d.getQualifications())       + "," +
            "\"licenseNumber\":"     + q(d.getLicenseNumber())        + "," +
            "\"availableDays\":"     + q(d.getAvailableDays())        + "," +
            "\"consultationFee\":"   + q(d.getConsultationFee())      + "," +
            "\"createdAt\":"         + q(d.getCreatedAt())            + "," +
            "\"updatedAt\":"         + q(d.getUpdatedAt()) +
            "}";
    }

    static String toJson(Appointment a) {
        return "{" +
            "\"id\":"              + q(a.getId())                   + "," +
            "\"patientId\":"       + q(a.getPatientId())            + "," +
            "\"doctorId\":"        + q(a.getDoctorId())             + "," +
            "\"appointmentDate\": " + q(a.getAppointmentDate())      + "," +
            "\"reason\":"          + q(a.getReason())               + "," +
            "\"status\":"          + q(a.getStatus())               + "," +
            "\"notes\":"           + q(a.getNotes())                + "," +
            "\"patientName\":"     + q(a.getPatientName())          + "," +
            "\"doctorName\":"      + q(a.getDoctorName())           + "," +
            "\"doctorSpecialty\": " + q(a.getDoctorSpecialty())      + "," +
            "\"createdAt\":"       + q(a.getCreatedAt())            + "," +
            "\"updatedAt\":"       + q(a.getUpdatedAt()) +
            "}";
    }

    private static String q(String v)   { return "\"" + esc(v) + "\""; }
    private static String nn(String s)  { return s == null ? "" : s; }
    private static String ts(Timestamp t) { return t == null ? "" : t.toInstant().toString(); }

    static String esc(String v) {
        if (v == null) return "";
        return v.replace("\\","\\\\").replace("\"","\\\"")
                .replace("\n","\\n").replace("\r","\\r").replace("\t","\\t");
    }

    private static String csvField(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    /** Very simple CSV line parser (handles quoted fields). */
    private static String[] parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                    else inQuotes = false;
                } else cur.append(ch);
            } else {
                if (ch == '"') inQuotes = true;
                else if (ch == ',') { fields.add(cur.toString()); cur.setLength(0); }
                else cur.append(ch);
            }
        }
        fields.add(cur.toString());
        return fields.toArray(new String[0]);
    }
}
