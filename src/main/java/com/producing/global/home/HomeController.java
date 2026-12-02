package com.producing.global.home;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

	@GetMapping
	public String rootHandler() {
		return "Welcome to the Global Application!";
	}
}