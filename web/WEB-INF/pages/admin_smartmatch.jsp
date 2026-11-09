<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Smart Match"/>
<%@ include file="../includes/header.jsp" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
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

<h2 class="h4 mt-4" id="evaluation">Evaluation run</h2>
<p class="text-muted">Runs 120 sample reports (never the real ones) through the same AI pipeline and measures how often it finds the right match.
    It uses about ${plan.needed > 0 ? plan.needed : 180} AI calls (fewer when it resumes from a cut-off run: embeddings already fetched are reused), one call every few seconds, from the same daily budget as real reports,
    and it stops by itself if the provider rate-limits us, the daily cap is reached or the reserve kept for students is reached.</p>
<c:choose>
    <c:when test="${eval.running}">
        <div class="card mb-3"><div class="card-body">
            <p class="mb-2">Running: ${eval.done} of ${eval.total} AI calls.</p>
            <div class="progress mb-3" role="progressbar" aria-label="Evaluation progress" aria-valuenow="${eval.percent}" aria-valuemin="0" aria-valuemax="100">
                <div class="progress-bar" style="width: ${eval.percent}%">${eval.percent}%</div>
            </div>
            <form method="post" action="${ctx}/admin/smartmatch" class="d-inline">
                <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                <input type="hidden" name="action" value="stop">
                <button type="submit" class="btn btn-outline-danger btn-sm">Stop</button>
            </form>
            <span class="text-muted small ms-2">Stops before the next AI call and keeps the numbers so far.</span>
        </div></div>
    </c:when>
    <c:otherwise>
        <div class="alert ${plan.ok ? 'alert-success' : 'alert-warning'}"><c:out value="${plan.message}"/></div>
        <form method="post" action="${ctx}/admin/smartmatch" class="mb-3">
            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
            <input type="hidden" name="action" value="start">
            <button type="submit" class="btn btn-primary" ${plan.ok ? '' : 'disabled'}>Start evaluation</button>
        </form>
    </c:otherwise>
</c:choose>

<c:if test="${eval.state == 'FAILED'}">
    <div class="alert alert-danger">The last run failed: <c:out value="${eval.message}"/></div>
</c:if>
<c:if test="${not eval.running and eval.result != null}">
    <c:set var="res" value="${eval.result}"/>
    <div class="card mb-3"><div class="card-body">
        <c:choose>
            <c:when test="${res.complete}"><h3 class="h5">Result: all ${res.queries} queries</h3></c:when>
            <c:otherwise>
                <h3 class="h5">Result: incomplete (${res.queries} of ${res.planned} queries)</h3>
                <p class="text-danger mb-2"><c:out value="${res.stopReason}"/> These numbers come from fewer queries and are only indicative.</p>
            </c:otherwise>
        </c:choose>
        <table class="table table-sm mb-0">
            <thead><tr><th>Measure</th><th class="text-end">Result</th><th class="text-end">Target</th></tr></thead>
            <tbody>
            <tr><td>Stage 1 finds the right report in its top 10 (recall@10)</td>
                <td class="text-end"><fmt:formatNumber value="${res.recall10}" maxFractionDigits="0"/>%</td><td class="text-end text-muted">measured only</td></tr>
            <tr><td>Right report in the top 3 suggestions (end-to-end)</td>
                <td class="text-end"><fmt:formatNumber value="${res.recall3}" maxFractionDigits="0"/>%</td>
                <td class="text-end">at least 90% <span class="badge ${res.recall3 >= 90 ? 'bg-success' : 'bg-danger'}">${res.recall3 >= 90 ? 'met' : 'missed'}</span></td></tr>
            <tr><td>Suggestions shown (confidence 60 or more) that are right (precision)</td>
                <td class="text-end"><fmt:formatNumber value="${res.precision}" maxFractionDigits="0"/>% of ${res.shown}</td>
                <td class="text-end">at least 70% <span class="badge ${res.precision >= 70 ? 'bg-success' : 'bg-danger'}">${res.precision >= 70 ? 'met' : 'missed'}</span></td></tr>
            <tr><td>Time to rank one report (median / slowest 5%)</td>
                <td class="text-end">${res.p50Ms} ms / ${res.p95Ms} ms</td>
                <td class="text-end">under 5000 ms <span class="badge ${res.p95Ms < 5000 ? 'bg-success' : 'bg-danger'}">${res.p95Ms < 5000 ? 'met' : 'missed'}</span></td></tr>
            <tr><td>Queries answered without the AI ranking (fell back to similarity only)</td>
                <td class="text-end">${res.degraded}</td><td class="text-end text-muted">fewer is better</td></tr>
            </tbody>
        </table>
    </div></div>
</c:if>
<%@ include file="../includes/footer.jsp" %>
