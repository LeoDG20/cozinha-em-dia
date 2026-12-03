package br.com.cozinhaemdia.controller;

import br.com.cozinhaemdia.config.Mensagens;
import br.com.cozinhaemdia.model.Amizade;
import br.com.cozinhaemdia.security.UsuarioAutenticado;
import br.com.cozinhaemdia.model.Usuario;
import br.com.cozinhaemdia.service.AmizadeService;
import br.com.cozinhaemdia.service.CompartilhamentoService;
import br.com.cozinhaemdia.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.Optional;

/** Amigos: enviar pedidos, aceitar ou recusar, desfazer amizades e convidar por link. */
@Controller
public class AmigosController {
    private final AmizadeService amizades;
    private final UsuarioService usuarios;
    private final CompartilhamentoService compartilhamentos;
    private final Mensagens mensagens;

    @Autowired
    public AmigosController(AmizadeService amizades, UsuarioService usuarios, CompartilhamentoService compartilhamentos, Mensagens mensagens) {
        this.amizades = amizades; this.usuarios = usuarios; this.compartilhamentos = compartilhamentos; this.mensagens = mensagens;
    }

    @GetMapping("/amigos")
    public String listar(@AuthenticationPrincipal UsuarioAutenticado auth, Model model) {
        model.addAttribute("amigos", amizades.amigos(auth.getId()));
        model.addAttribute("recebidos", amizades.pedidosRecebidos(auth.getId()));
        model.addAttribute("enviados", amizades.pedidosEnviados(auth.getId()));
        model.addAttribute("totalRecebidas", compartilhamentos.recebidas(auth.getId()).size());
        model.addAttribute("linkConvite", ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/convite/").path(usuarios.codigoDeConvite(auth.getId())).toUriString());
        return "amigos";
    }

    @PostMapping("/amigos/link/renovar")
    public String renovarLink(@AuthenticationPrincipal UsuarioAutenticado auth, RedirectAttributes flash) {
        usuarios.renovarCodigoDeConvite(auth.getId());
        flash.addFlashAttribute("sucesso", mensagens.get("msg.convite.novo"));
        return "redirect:/amigos";
    }

    @GetMapping("/convite/{codigo}")
    public String verConvite(@PathVariable String codigo, @AuthenticationPrincipal UsuarioAutenticado auth, Model model) {
        usuarios.donoDoConvite(codigo).ifPresent(dono -> {
            model.addAttribute("anfitriao", dono);
            model.addAttribute("relacao", amizades.relacao(auth.getId(), dono.getId()).name());
            model.addAttribute("codigo", codigo);
        });
        return "convite";
    }

    /** O pedido pelo link segue as mesmas regras do pedido por e-mail: a outra pessoa ainda precisa confirmar. */
    @PostMapping("/convite/{codigo}")
    public String aceitarConvite(@PathVariable String codigo, @AuthenticationPrincipal UsuarioAutenticado auth, RedirectAttributes flash) {
        Optional<Usuario> dono = usuarios.donoDoConvite(codigo);
        if (dono.isEmpty()) {
            flash.addFlashAttribute("erro", mensagens.get("convite.invalido"));
            return "redirect:/amigos";
        }
        return convidar(auth, dono.get().getEmail(), flash);
    }

    @PostMapping("/amigos")
    public String convidar(@AuthenticationPrincipal UsuarioAutenticado auth, @RequestParam String email, RedirectAttributes flash) {
        try {
            Amizade a = amizades.convidar(usuarios.buscar(auth.getId()), email);
            flash.addFlashAttribute("sucesso", a.isAceita()
                    ? mensagens.get("msg.amigos.pedido-cruzado", a.outro(auth.getId()).getNome())
                    : mensagens.get("msg.amigos.pedido-enviado", a.getDestinatario().getNome()));
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("erro", mensagens.de(ex));
        }
        return "redirect:/amigos";
    }

    @PostMapping("/amigos/{id}/aceitar")
    public String aceitar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth, RedirectAttributes flash) {
        try {
            Amizade a = amizades.aceitar(id, auth.getId());
            flash.addFlashAttribute("sucesso", mensagens.get("msg.amigos.aceito", a.getSolicitante().getNome()));
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("erro", mensagens.de(ex)); }
        return "redirect:/amigos";
    }

    @PostMapping("/amigos/{id}/recusar")
    public String recusar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth, RedirectAttributes flash) {
        try { amizades.recusarOuCancelar(id, auth.getId()); flash.addFlashAttribute("sucesso", mensagens.get("msg.amigos.pedido-removido")); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("erro", mensagens.de(ex)); }
        return "redirect:/amigos";
    }

    @PostMapping("/amigos/{id}/desfazer")
    public String desfazer(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth, RedirectAttributes flash) {
        try { amizades.desfazer(id, auth.getId()); flash.addFlashAttribute("sucesso", mensagens.get("msg.amigos.desfeita")); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("erro", mensagens.de(ex)); }
        return "redirect:/amigos";
    }
}
