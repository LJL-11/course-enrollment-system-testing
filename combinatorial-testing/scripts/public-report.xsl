<?xml version="1.0" encoding="UTF-8"?>
<!-- Exclude machine, classpath and local account properties from the exported Ant pages.
     Keep every testcase, failure, stack trace and test observation intact. -->
<xsl:stylesheet xmlns:xsl="http://www.w3.org/1999/XSL/Transform" version="1.0">
    <xsl:output method="xml" encoding="UTF-8"/>
    <xsl:template match="@*|node()">
        <xsl:copy>
            <xsl:apply-templates select="@*|node()"/>
        </xsl:copy>
    </xsl:template>
    <xsl:template match="properties"><properties/></xsl:template>
</xsl:stylesheet>
