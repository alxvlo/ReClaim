<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Smart Match"/>
<%@ include file="../includes/header.jsp" %>
<h1 class="h3 mb-1">Smart Match <span class="badge bg-secondary fs-6">settings are read-only</span></h1>
<p class="text-muted">Matching runs on a remote AI service, one call at a time, with a daily cap. Nothing here can change the settings; edit
    <code>conf/smartmatch.properties</code> on the server.</p>
<c:choose>
    <c:when test="${status.enabled}">
        <div class="alert alert-success">Smart Match is on. Embeddings: <strong><c:out value="${status.embedModel}"/></strong>.
            Ranking: <strong><c:out value="${status.rankModel}"/></strong>.</div>
    </c:when>
    <c:otherwise>
        <div class="alert alert-warning">Smart Match is off: no AI key is configured. Filing, searching and claiming work as usual; the match panel is hidden.</div>
    </c:otherwise>
</c:choose>
<div class="card"><div class="card-body">
    <dl class="row mb-0">
        <dt class="col-sm-4">AI calls today</dt><dd class="col-sm-8">${status.callsToday} of ${status.dailyCap}</dd>
        <dt class="col-sm-4">Rate-limit cool-down</dt>
        <dd class="col-sm-8"><c:choose><c:when test="${status.coolSeconds > 0}">Paused for ${status.coolSeconds} more seconds</c:when><c:otherwise>None</c:otherwise></c:choose></dd>
        <dt class="col-sm-4">Queued matches</dt><dd class="col-sm-8">${status.queued} (limit 50)</dd>
        <dt class="col-sm-4">Queue high-water mark</dt><dd class="col-sm-8">${status.queueHighWater}</dd>
        <dt class="col-sm-4">Matches finished</dt><dd class="col-sm-8">${status.done}</dd>
        <dt class="col-sm-4">Matches failed</dt><dd class="col-sm-8">${status.failed}</dd>
        <dt class="col-sm-4">Matches dropped (queue full)</dt><dd class="col-sm-8">${status.dropped}
            <span class="text-muted small">Staff can press "Find matches again" on the item page.</span></dd>
    </dl>
</div></div>

<%@ include file="../includes/footer.jsp" %>
