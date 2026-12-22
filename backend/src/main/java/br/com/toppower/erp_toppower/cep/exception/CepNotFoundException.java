package br.com.toppower.erp_toppower.cep.exception;

public class CepNotFoundException extends RuntimeException {

    public CepNotFoundException(String cep) {
        super("CEP " + cep + " não encontrado na base local. Confira o CEP ou preencha o endereço manualmente.");
    }
}
