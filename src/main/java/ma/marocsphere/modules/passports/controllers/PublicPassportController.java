package ma.marocsphere.modules.passports.controllers;

import java.util.List;

import ma.marocsphere.core.responses.ApiResponse;
import ma.marocsphere.modules.passports.dto.PassportDtos;
import ma.marocsphere.modules.passports.services.PassportService;
import ma.marocsphere.modules.passports.services.PassportViewer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** What the QR code of an object opens, without signing in (D-215). */
@RestController
@RequestMapping("/api/public/passports")
public class PublicPassportController {

	private final PassportService passports;
	private final PassportViewer viewer;

	public PublicPassportController(PassportService passports, PassportViewer viewer) {
		this.passports = passports;
		this.viewer = viewer;
	}

	@GetMapping
	public ApiResponse<List<PassportDtos.PublicRef>> ofProduct(@RequestParam String productId) {
		return ApiResponse.ok(passports.publicOf(productId)
			.stream()
			.map(p -> new PassportDtos.PublicRef(p.getNumber(), p.getName()))
			.toList());
	}

	@GetMapping("/{number:\\d{1,9}}")
	public ApiResponse<PassportDtos.PublicPassport> passport(@PathVariable int number) {
		return ApiResponse.ok(viewer.view(passports.requirePublic(number)));
	}
}
