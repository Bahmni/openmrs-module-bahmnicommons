package org.bahmni.module.bahmnicommons.api.service.impl;

import org.bahmni.module.bahmnicommons.api.configuration.ModuleAppConfig;
import org.bahmni.module.bahmnicommons.api.context.AppContext;
import org.bahmni.module.bahmnicommons.api.service.ModuleAppConfigService;
import org.openmrs.api.AdministrationService;
import org.openmrs.api.context.Context;
import org.openmrs.module.webservices.rest.SimpleObject;
import org.openmrs.util.PrivilegeConstants;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.transaction.annotation.Transactional;

import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.stream.Collectors;


public class ModuleAppConfigServiceImpl implements ModuleAppConfigService {

    private AdministrationService administrationService;
    private AppContext appContext;

    public ModuleAppConfigServiceImpl(AppContext appContext, @Qualifier("adminService") AdministrationService administrationService) {
        this.administrationService = administrationService;
        this.appContext = appContext;
    }


    @Override
    @Transactional(readOnly = true)
    @Cacheable( value = "bahmnicommonsModuleAppProperties" )
    public List<Object> getAppProperties(@NotNull List<String> moduleNames) {
        List<ModuleAppConfig> appConfigs = appContext.getRegisteredComponents(ModuleAppConfig.class);
        return appConfigs.stream()
                .filter(moduleAppConfig -> moduleNames.contains(moduleAppConfig.getModuleName()))
                .flatMap(cfg -> cfg.getGlobalAppProperties().stream())
                .distinct()
                .map(property -> propertyWith(property, readGlobalProperty(property)))
                .collect(Collectors.toList());
    }

    /**
     * Reads a global property without depending on the caller's privileges. The login page reads the
     * locale properties before a session exists, and {@code AdministrationService#getGlobalProperty}
     * is {@code @Authorized(Get Global Properties)}, so the privilege is granted only for the duration
     * of this read. Exposure stays bounded by each module's declared {@code getGlobalAppProperties()}.
     */
    private String readGlobalProperty(String property) {
        Context.addProxyPrivilege(PrivilegeConstants.GET_GLOBAL_PROPERTIES);
        try {
            return administrationService.getGlobalProperty(property);
        } finally {
            Context.removeProxyPrivilege(PrivilegeConstants.GET_GLOBAL_PROPERTIES);
        }
    }

    private SimpleObject propertyWith(String property, String value) {
        SimpleObject simpleObject = new SimpleObject();
        simpleObject.add("property", property);
        simpleObject.add("value", value);
        return simpleObject;
    }

}
