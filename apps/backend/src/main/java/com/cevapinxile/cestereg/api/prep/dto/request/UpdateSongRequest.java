/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.request;

/**
 * New metadata of an existing song.
 *
 * @param authors song authors
 * @param title song title
 * @author denijal
 */
public record UpdateSongRequest(String authors, String title) {}
