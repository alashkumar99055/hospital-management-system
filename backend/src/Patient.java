public class Patient {
    private String id;
    private String name;
    private String phone;
    private String email;
    private String dateOfBirth;
    private String gender;         // Male | Female | Other
    private String address;
    private String medicalHistory;
    private String createdAt;
    private String updatedAt;

    public Patient() {}

    public Patient(String id, String name, String phone, String email,
                   String dateOfBirth, String gender, String address,
                   String medicalHistory, String createdAt, String updatedAt) {
        this.id               = id;
        this.name             = name;
        this.phone            = phone;
        this.email            = email;
        this.dateOfBirth      = dateOfBirth;
        this.gender           = gender;
        this.address          = address;
        this.medicalHistory   = medicalHistory;
        this.createdAt        = createdAt;
        this.updatedAt        = updatedAt;
    }

    public String getId()                    { return id; }
    public void setId(String id)             { this.id = id; }

    public String getName()                  { return name; }
    public void setName(String name)         { this.name = name; }

    public String getPhone()                 { return phone; }
    public void setPhone(String phone)       { this.phone = phone; }

    public String getEmail()                 { return email; }
    public void setEmail(String email)       { this.email = email; }

    public String getDateOfBirth()           { return dateOfBirth; }
    public void setDateOfBirth(String dob)   { this.dateOfBirth = dob; }

    public String getGender()                { return gender; }
    public void setGender(String gender)     { this.gender = gender; }

    public String getAddress()               { return address; }
    public void setAddress(String address)   { this.address = address; }

    public String getMedicalHistory()        { return medicalHistory; }
    public void setMedicalHistory(String mh) { this.medicalHistory = mh; }

    public String getCreatedAt()             { return createdAt; }
    public void setCreatedAt(String ca)      { this.createdAt = ca; }

    public String getUpdatedAt()             { return updatedAt; }
    public void setUpdatedAt(String ua)      { this.updatedAt = ua; }
}
