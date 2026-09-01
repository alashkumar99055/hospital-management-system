public class Doctor {
    private String id;
    private String name;
    private String phone;
    private String email;
    private String specialty;          // Cardiology | Neurology | Orthopedics | Pediatrics | etc
    private String qualifications;
    private String licenseNumber;
    private String availableDays;      // Comma-separated: Monday,Tuesday,Wednesday...
    private String consultationFee;
    private String createdAt;
    private String updatedAt;

    public Doctor() {}

    public Doctor(String id, String name, String phone, String email,
                  String specialty, String qualifications, String licenseNumber,
                  String availableDays, String consultationFee,
                  String createdAt, String updatedAt) {
        this.id                = id;
        this.name              = name;
        this.phone             = phone;
        this.email             = email;
        this.specialty         = specialty;
        this.qualifications    = qualifications;
        this.licenseNumber     = licenseNumber;
        this.availableDays     = availableDays;
        this.consultationFee   = consultationFee;
        this.createdAt         = createdAt;
        this.updatedAt         = updatedAt;
    }

    public String getId()                      { return id; }
    public void setId(String id)               { this.id = id; }

    public String getName()                    { return name; }
    public void setName(String name)           { this.name = name; }

    public String getPhone()                   { return phone; }
    public void setPhone(String phone)         { this.phone = phone; }

    public String getEmail()                   { return email; }
    public void setEmail(String email)         { this.email = email; }

    public String getSpecialty()               { return specialty; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }

    public String getQualifications()          { return qualifications; }
    public void setQualifications(String q)    { this.qualifications = q; }

    public String getLicenseNumber()           { return licenseNumber; }
    public void setLicenseNumber(String ln)    { this.licenseNumber = ln; }

    public String getAvailableDays()           { return availableDays; }
    public void setAvailableDays(String ad)    { this.availableDays = ad; }

    public String getConsultationFee()         { return consultationFee; }
    public void setConsultationFee(String cf)  { this.consultationFee = cf; }

    public String getCreatedAt()               { return createdAt; }
    public void setCreatedAt(String ca)        { this.createdAt = ca; }

    public String getUpdatedAt()               { return updatedAt; }
    public void setUpdatedAt(String ua)        { this.updatedAt = ua; }
}
