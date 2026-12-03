package br.com.cozinhaemdia.model;

import jakarta.persistence.*;

@Entity
@Table(name = "usuarios")
public class Usuario {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 100)
    private String nome;
    @Column(nullable = false, unique = true, length = 160)
    private String email;
    @Column(nullable = false, name = "senha", length = 100)
    private String senha;
    /** Código aleatório do link de convite; criado na primeira vez em que a pessoa abre a tela de amigos. */
    @Column(name = "codigo_convite", unique = true, length = 32)
    private String codigoConvite;

    public Usuario() {}
    public Usuario(String nome, String email, String senha) { this.nome = nome; this.email = email; this.senha = senha; }
    public Long getId() { return id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getSenha() { return senha; }
    public void setSenha(String senha) { this.senha = senha; }
    public String getCodigoConvite() { return codigoConvite; }
    public void setCodigoConvite(String codigoConvite) { this.codigoConvite = codigoConvite; }
}
