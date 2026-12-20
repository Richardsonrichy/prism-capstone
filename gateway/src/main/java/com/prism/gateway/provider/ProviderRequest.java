
package com.prism.gateway.provider;

import java.util.List;

public record ProviderRequest(String model,List<ProviderMessage> messages) 
{

    public record ProviderMessage(String role,String content ) 
    {
    }
}
