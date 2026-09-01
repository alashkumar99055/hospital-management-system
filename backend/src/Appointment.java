public class Appointment {
    private String id;
    private String patientId;
    private String doctorId;
    private String appointmentDate;    // ISO 8601 format: 2024-12-25T14:30:00
    private String reason;
    private String status;             // Scheduled | Completed | Cancelled | No-show
    private String notes;
    private String createdAt;
    private String updatedAt;
    
    // For display purposes
    private String patientName;
    private String doctorName;
    private String doctorSpecialty;

    public Appointment() {}

    public Appointment(String id, String patientId, String doctorId,
                      String appointmentDate, String reason, String status,
                      String notes, String createdAt, String updatedAt) {
        this.id               = id;
        this.patientId        = patientId;
        this.doctorId         = doctorId;
        this.appointmentDate  = appointmentDate;
        this.reason           = reason;
        this.status           = status;
        this.notes            = notes;
        this.createdAt        = createdAt;
        this.updatedAt        = updatedAt;
    }

    public String getId()                      { return id; }
    public void setId(String id)               { this.id = id; }

    public String getPatientId()               { return patientId; }
    public void setPatientId(String pid)       { this.patientId = pid; }

    public String getDoctorId()                { return doctorId; }
    public void setDoctorId(String did)        { this.doctorId = did; }

    public String getAppointmentDate()         { return appointmentDate; }
    public void setAppointmentDate(String ad)  { this.appointmentDate = ad; }

    public String getReason()                  { return reason; }
    public void setReason(String reason)       { this.reason = reason; }

    public String getStatus()                  { return status; }
    public void setStatus(String status)       { this.status = status; }

    public String getNotes()                   { return notes; }
    public void setNotes(String notes)         { this.notes = notes; }

    public String getCreatedAt()               { return createdAt; }
    public void setCreatedAt(String ca)        { this.createdAt = ca; }

    public String getUpdatedAt()               { return updatedAt; }
    public void setUpdatedAt(String ua)        { this.updatedAt = ua; }

    public String getPatientName()             { return patientName; }
    public void setPatientName(String pn)      { this.patientName = pn; }

    public String getDoctorName()              { return doctorName; }
    public void setDoctorName(String dn)       { this.doctorName = dn; }

    public String getDoctorSpecialty()         { return doctorSpecialty; }
    public void setDoctorSpecialty(String ds)  { this.doctorSpecialty = ds; }
}
