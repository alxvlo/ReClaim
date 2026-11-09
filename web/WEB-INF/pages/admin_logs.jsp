<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Activity log"/>
<%@ include file="../includes/header.jsp" %>
<h1 class="h3 mb-3">Activity log</h1>
<form method="get" action="${ctx}/admin/logs" class="row g-2 mb-3">
    <div class="col-md-4"><input type="search" class="form-control" name="q" placeholder="Person or details" value="<c:out value='${q}'/>"></div>
    <div class="col-md-3">
        <select class="form-select" name="action" aria-label="Action">
            <option value="">Any action</option>
            <c:forEach var="a" items="${actions}"><option value="${a}" ${a == action ? 'selected' : ''}>${a}</option></c:forEach>
        </select>
    </div>
    <div class="col-md-3">
        <select class="form-select" name="entity" aria-label="Entity">
            <option value="">Users, reports and claims</option>
            <c:forEach var="e" items="${['USER', 'REPORT', 'CLAIM']}"><option value="${e}" ${e == entity ? 'selected' : ''}>${e}</option></c:forEach>
        </select>
    </div>
    <div class="col-md-2 d-grid"><button type="submit" class="btn btn-outline-secondary">Filter</button></div>
</form>
<table class="table table-sm align-middle">
    <thead>
        <tr>
            <th><a href="<c:out value='${base}sort=time&dir=${param.sort == "time" && param.dir == "asc" ? "desc" : "asc"}'/>">When</a></th>
            <th><a href="<c:out value='${base}sort=actor&dir=${param.sort == "actor" && param.dir == "asc" ? "desc" : "asc"}'/>">Who</a></th>
            <th><a href="<c:out value='${base}sort=action&dir=${param.sort == "action" && param.dir == "asc" ? "desc" : "asc"}'/>">Action</a></th>
            <th>On</th>
            <th>Details</th>
        </tr>
    </thead>
    <tbody>
        <c:forEach var="l" items="${pg.items}">
            <tr>
                <td class="text-nowrap"><c:out value="${l.createdDisplay}"/></td>
                <td><c:out value="${l.actorName}"/></td>
                <td><code><c:out value="${l.action}"/></code></td>
                <td><c:out value="${l.entityType}"/> #${l.entityId}</td>
                <td><c:out value="${l.details}"/></td>
            </tr>
        </c:forEach>
    </tbody>
</table>
<%@ include file="../includes/pager.jsp" %>
<%@ include file="../includes/footer.jsp" %>
