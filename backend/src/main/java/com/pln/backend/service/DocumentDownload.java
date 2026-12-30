package com.pln.backend.service;

import java.io.InputStream;

public record DocumentDownload(InputStream content, String filename, String contentType) {
}
